package judgels.contest.submission.bundle;

import static jakarta.ws.rs.core.HttpHeaders.AUTHORIZATION;
import static jakarta.ws.rs.core.MediaType.APPLICATION_JSON;
import static judgels.core.JudgelsRequestChecks.checkAllowed;
import static judgels.core.JudgelsRequestChecks.checkFound;
import static judgels.core.JudgelsRequestChecks.checkRequired;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Lists;
import io.dropwizard.hibernate.UnitOfWork;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import judgels.api.catalog.problem.ProblemType;
import judgels.api.catalog.problem.bundle.BundleItem;
import judgels.api.catalog.problem.bundle.Item;
import judgels.api.catalog.problem.bundle.ItemType;
import judgels.api.catalog.problem.bundle.ProblemWorksheet;
import judgels.api.contest.Contest;
import judgels.api.contest.problem.ContestProblem;
import judgels.api.contest.submission.ContestSubmissionConfig;
import judgels.api.contest.submission.bundle.ContestItemSubmissionsResponse;
import judgels.api.contest.submission.bundle.ContestSubmissionSummaryResponse;
import judgels.api.profile.Profile;
import judgels.api.submission.bundle.Grading;
import judgels.api.submission.bundle.ItemSubmission;
import judgels.api.submission.bundle.ItemSubmissionData;
import judgels.catalog.problem.ProblemService;
import judgels.contest.ContestStore;
import judgels.contest.contestant.ContestContestantStore;
import judgels.contest.problem.ContestProblemRoleChecker;
import judgels.contest.problem.ContestProblemStore;
import judgels.contest.submission.ContestSubmissionRoleChecker;
import judgels.core.api.AuthHeader;
import judgels.persistence.api.Page;
import judgels.profile.ProfileStore;
import judgels.session.ActorChecker;
import judgels.submission.bundle.ItemSubmissionGraderRegistry;
import judgels.submission.bundle.ItemSubmissionRegrader;
import judgels.submission.bundle.ItemSubmissionStore;
import judgels.user.UserStore;

@Path("/api/v2/contests/submissions/bundle")
public class ContestItemSubmissionResource {
    private static final int PAGE_SIZE = 20;

    @Inject protected ActorChecker actorChecker;
    @Inject protected ContestStore contestStore;
    @Inject protected ContestContestantStore contestContestantStore;
    @Inject @ContestItemSubmissionStore protected ItemSubmissionStore submissionStore;
    @Inject protected ContestSubmissionRoleChecker submissionRoleChecker;
    @Inject protected ContestProblemRoleChecker problemRoleChecker;
    @Inject protected ContestProblemStore problemStore;
    @Inject protected ItemSubmissionGraderRegistry itemSubmissionGraderRegistry;
    @Inject @ContestItemSubmissionRegrader protected ItemSubmissionRegrader itemSubmissionRegrader;
    @Inject protected ProfileStore profileStore;
    @Inject protected UserStore userStore;
    @Inject protected ProblemService problemService;

    @Inject public ContestItemSubmissionResource() {}

    @GET
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ContestItemSubmissionsResponse getItemSubmissions(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @QueryParam("contestJid") String contestJid,
            @QueryParam("username") Optional<String> username,
            @QueryParam("problemAlias") Optional<String> problemAlias,
            @QueryParam("page") @DefaultValue("1") int pageNumber) {

        String actorJid = actorChecker.check(authHeader);
        checkRequired("contestJid", contestJid);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(submissionRoleChecker.canViewOwn(actorJid, contest));

        boolean canSupervise = submissionRoleChecker.canSupervise(actorJid, contest);
        Optional<String> userJid = byUserJid(username);
        checkAllowed(canSupervise || userJid.orElse(actorJid).equals(actorJid));

        Page<ItemSubmission> submissions = submissionStore.getSubmissions(
                contestJid,
                canSupervise ? userJid : Optional.of(actorJid),
                byProblemJid(contestJid, problemAlias),
                pageNumber,
                PAGE_SIZE);

        boolean canManage = submissionRoleChecker.canManage(actorJid, contest);
        if (!canManage) {
            submissions = submissions.mapPage(p -> Lists.transform(p, ItemSubmission::withoutGrading));
        }

        List<String> userJidsSortedByUsername;
        Set<String> userJids;

        List<String> problemJidsSortedByAlias;
        Collection<String> problemJids;

        userJids = submissions.getPage().stream().map(ItemSubmission::getUserJid).collect(Collectors.toSet());
        if (canSupervise) {
            userJids.addAll(contestContestantStore.getApprovedContestantJids(contestJid));
            userJidsSortedByUsername = Lists.newArrayList(userJids);

            problemJidsSortedByAlias = problemStore.getProblemJids(contestJid);
            problemJids = problemJidsSortedByAlias;
        } else {
            userJidsSortedByUsername = Collections.emptyList();

            problemJidsSortedByAlias = Collections.emptyList();
            problemJids = Lists.transform(submissions.getPage(), ItemSubmission::getProblemJid);
        }

        Map<String, Profile> profilesMap = profileStore.getProfiles(userJids, contest.getBeginTime());

        userJidsSortedByUsername.sort((u1, u2) -> {
            String usernameA = profilesMap.containsKey(u1) ? profilesMap.get(u1).getUsername() : u1;
            String usernameB = profilesMap.containsKey(u2) ? profilesMap.get(u2).getUsername() : u2;
            return usernameA.compareTo(usernameB);
        });

        ContestSubmissionConfig config = new ContestSubmissionConfig.Builder()
                .canSupervise(canSupervise)
                .canManage(submissionRoleChecker.canManage(actorJid, contest))
                .userJids(userJidsSortedByUsername)
                .problemJids(problemJidsSortedByAlias)
                .build();

        Map<String, String> problemAliasesMap = problemStore.getProblemAliasesByJids(contestJid, problemJids);

        var itemJids = Lists.transform(submissions.getPage(), ItemSubmission::getItemJid);
        var submittedProblemJids = Lists.transform(submissions.getPage(), ItemSubmission::getProblemJid);
        Map<String, BundleItem> itemsMap = problemService.getItems(submittedProblemJids, itemJids);
        Map<String, Integer> itemNumbersMap = itemsMap.entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        entry -> entry.getValue().getNumber().orElse(0))
                );
        Map<String, ItemType> itemTypesMap = itemsMap.entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        entry -> entry.getValue().getType())
                );

        return new ContestItemSubmissionsResponse.Builder()
                .data(submissions)
                .config(config)
                .profilesMap(profilesMap)
                .problemAliasesMap(problemAliasesMap)
                .itemNumbersMap(itemNumbersMap)
                .itemTypesMap(itemTypesMap)
                .build();
    }

    @POST
    @Consumes(APPLICATION_JSON)
    @UnitOfWork
    public void createItemSubmission(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            ItemSubmissionData data) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound(
                "Contest", data.getContainerJid(), contestStore.getContestByJid(data.getContainerJid()));
        ContestProblem problem = checkFound(
                "Problem",
                data.getProblemAlias(),
                problemStore.getProblemByAlias(data.getContainerJid(), data.getProblemAlias()));
        String problemJid = problem.getProblemJid();
        checkAllowed(problemRoleChecker.canSubmit(actorJid, contest, problem, 0));
        problemService.checkProblemType(problemJid, ProblemType.BUNDLE);

        Item item = checkFound("Item", data.getItemJid(), problemService.getItem(problemJid, data.getItemJid()));

        if (data.getAnswer().trim().isEmpty()) {
            submissionStore.deleteSubmission(
                    data.getContainerJid(), problemJid, data.getItemJid(), actorJid);
        } else {
            Grading grading = itemSubmissionGraderRegistry
                    .get(item.getType())
                    .grade(item, data.getAnswer());

            submissionStore.upsertSubmission(
                    data.getContainerJid(),
                    problemJid,
                    data.getItemJid(),
                    data.getAnswer(),
                    grading,
                    actorJid
            );
        }
    }

    @GET
    @Path("/answers")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public Map<String, ItemSubmission> getLatestItemSubmissions(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @QueryParam("contestJid") String contestJid,
            @QueryParam("username") Optional<String> username,
            @QueryParam("problemAlias") String problemAlias) {

        String actorJid = actorChecker.check(authHeader);
        checkRequired("contestJid", contestJid);
        checkRequired("problemAlias", problemAlias);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(submissionRoleChecker.canViewOwn(actorJid, contest));

        boolean canSupervise = submissionRoleChecker.canSupervise(actorJid, contest);
        String userJid = byUserJid(username).orElse(actorJid);
        checkAllowed(canSupervise || userJid.equals(actorJid));

        ContestProblem problem = checkFound(
                "Problem", problemAlias, problemStore.getProblemByAlias(contestJid, problemAlias));

        List<ItemSubmission> submissions = submissionStore.getLatestSubmissionsByUserForProblemInContainer(
                contestJid,
                problem.getProblemJid(),
                userJid);

        return submissions.stream()
                .map(ItemSubmission::withoutGrading)
                .collect(Collectors.toMap(ItemSubmission::getItemJid, Function.identity()));
    }

    @GET
    @Path("/summary")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ContestSubmissionSummaryResponse getItemSubmissionSummary(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @QueryParam("contestJid") String contestJid,
            @QueryParam("username") Optional<String> username,
            @QueryParam("language") Optional<String> language) {

        String actorJid = actorChecker.check(authHeader);
        checkRequired("contestJid", contestJid);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(submissionRoleChecker.canViewOwn(actorJid, contest));

        boolean canSupervise = submissionRoleChecker.canSupervise(actorJid, contest);
        String userJid = byUserJid(username).orElse(actorJid);
        checkAllowed(canSupervise || userJid.equals(actorJid));

        List<? extends ItemSubmission> submissions = submissionStore.getLatestSubmissionsByUserInContainer(
                contestJid,
                userJid);

        boolean canManage = submissionRoleChecker.canManage(actorJid, contest);
        if (!canManage) {
            submissions = submissions.stream().map(ItemSubmission::withoutGrading).collect(Collectors.toList());
        }

        Map<String, ItemSubmission> submissionsByItemJid = submissions.stream()
                .collect(Collectors.toMap(ItemSubmission::getItemJid, Function.identity()));

        List<String> bundleProblemJidsSortedByAlias = problemStore.getProblemJids(contestJid).stream()
                .filter(problemJid -> problemService.getProblem(problemJid).getType().equals(ProblemType.BUNDLE))
                .collect(Collectors.toList());
        Map<String, String> problemAliasesByProblemJid = problemStore.getProblemAliasesByJids(
                contestJid, ImmutableSet.copyOf(bundleProblemJidsSortedByAlias));

        Map<String, List<String>> itemJidsByProblemJid = new HashMap<>();
        Map<String, ItemType> itemTypesByItemJid = new HashMap<>();
        for (String problemJid : bundleProblemJidsSortedByAlias) {
            ProblemWorksheet worksheet = problemService.getBundleProblemWorksheet(null, null, problemJid, language);
            List<Item> items = worksheet.getItems().stream()
                    .filter(item -> !item.getType().equals(ItemType.STATEMENT))
                    .collect(Collectors.toList());
            items.sort(Comparator.comparingInt(item -> item.getNumber().get()));

            items.stream().forEach(item -> itemTypesByItemJid.put(item.getJid(), item.getType()));

            itemJidsByProblemJid.put(
                    problemJid,
                    items.stream().map(Item::getJid).collect(Collectors.toList())
            );
        }

        Map<String, String> problemNamesByProblemJid = problemService.getProblemNames(
                ImmutableSet.copyOf(bundleProblemJidsSortedByAlias), language);

        Profile profile = profileStore.getProfile(userJid, contest.getBeginTime());

        ContestSubmissionConfig config = new ContestSubmissionConfig.Builder()
                .canSupervise(canSupervise)
                .canManage(canManage)
                .userJids(ImmutableList.of(userJid))
                .problemJids(bundleProblemJidsSortedByAlias)
                .build();

        return new ContestSubmissionSummaryResponse.Builder()
                .profile(profile)
                .config(config)
                .itemJidsByProblemJid(itemJidsByProblemJid)
                .submissionsByItemJid(submissionsByItemJid)
                .itemTypesMap(itemTypesByItemJid)
                .problemAliasesMap(problemAliasesByProblemJid)
                .problemNamesMap(problemNamesByProblemJid)
                .build();
    }

    @POST
    @Path("/{submissionJid}/regrade")
    @UnitOfWork
    public void regradeItemSubmission(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("submissionJid") String submissionJid) {

        String actorJid = actorChecker.check(authHeader);
        ItemSubmission submission = checkFound(
                "Submission", submissionJid, submissionStore.getSubmissionByJid(submissionJid));
        Contest contest = checkFound(
                "Contest", submission.getContainerJid(), contestStore.getContestByJid(submission.getContainerJid()));
        checkAllowed(submissionRoleChecker.canManage(actorJid, contest));

        itemSubmissionRegrader.regradeSubmission(submission);
    }

    @POST
    @Path("/regrade")
    @UnitOfWork
    public void regradeItemSubmissions(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @QueryParam("contestJid") String contestJid,
            @QueryParam("username") Optional<String> username,
            @QueryParam("problemAlias") Optional<String> problemAlias) {

        String actorJid = actorChecker.check(authHeader);
        checkRequired("contestJid", contestJid);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(submissionRoleChecker.canManage(actorJid, contest));

        itemSubmissionRegrader.regradeSubmissions(
                contestJid,
                byUserJid(username),
                byProblemJid(contestJid, problemAlias));
    }

    private Optional<String> byUserJid(Optional<String> username) {
        return username.map(u -> checkFound("User", u, userStore.translateUsernameToJid(u)));
    }

    private Optional<String> byProblemJid(String contestJid, Optional<String> problemAlias) {
        return problemAlias.map(alias -> checkFound("Problem", alias, problemStore.getProblemByAlias(contestJid, alias)))
                .map(ContestProblem::getProblemJid);
    }
}

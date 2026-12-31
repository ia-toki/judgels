package judgels.training.submission.bundle;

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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import judgels.api.catalog.problem.ProblemType;
import judgels.api.catalog.problem.bundle.BundleItem;
import judgels.api.catalog.problem.bundle.Item;
import judgels.api.catalog.problem.bundle.ItemType;
import judgels.api.profile.Profile;
import judgels.api.submission.bundle.Grading;
import judgels.api.submission.bundle.ItemSubmission;
import judgels.api.submission.bundle.ItemSubmissionData;
import judgels.api.training.submission.TrainingSubmissionConfig;
import judgels.api.training.submission.bundle.TrainingItemSubmissionsResponse;
import judgels.api.training.submission.bundle.TrainingSubmissionSummaryResponse;
import judgels.catalog.problem.ProblemService;
import judgels.core.api.AuthHeader;
import judgels.persistence.api.Page;
import judgels.profile.ProfileStore;
import judgels.session.ActorChecker;
import judgels.submission.bundle.ItemSubmissionConsumer;
import judgels.submission.bundle.ItemSubmissionGraderRegistry;
import judgels.submission.bundle.ItemSubmissionRegrader;
import judgels.submission.bundle.ItemSubmissionStore;
import judgels.training.chapter.ChapterStore;
import judgels.training.chapter.problem.ChapterProblemStore;
import judgels.training.problemset.ProblemSetStore;
import judgels.training.problemset.problem.ProblemSetProblemStore;
import judgels.training.submission.TrainingSubmissionRoleChecker;
import judgels.training.submission.TrainingSubmissionUtils;
import judgels.user.UserStore;

@Path("/api/v4/training/submissions/bundle")
public class TrainingItemSubmissionResource {
    private static final int PAGE_SIZE = 20;

    @Inject protected ActorChecker actorChecker;
    @Inject @TrainingItemSubmissionStore protected ItemSubmissionStore submissionStore;
    @Inject protected TrainingSubmissionRoleChecker submissionRoleChecker;
    @Inject protected ItemSubmissionGraderRegistry itemSubmissionGraderRegistry;
    @Inject @TrainingItemSubmissionRegrader protected ItemSubmissionRegrader itemSubmissionRegrader;
    @Inject protected ProfileStore profileStore;
    @Inject protected UserStore userStore;
    @Inject protected ProblemService problemService;
    @Inject protected ItemSubmissionConsumer itemSubmissionConsumer;

    @Inject protected ProblemSetStore problemSetStore;
    @Inject protected ProblemSetProblemStore problemSetProblemStore;
    @Inject protected ChapterStore chapterStore;
    @Inject protected ChapterProblemStore chapterProblemStore;

    @Inject public TrainingItemSubmissionResource() {}

    @GET
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public TrainingItemSubmissionsResponse getItemSubmissions(
            @HeaderParam(AUTHORIZATION) Optional<AuthHeader> authHeader,
            @QueryParam("containerJid") String containerJid,
            @QueryParam("username") Optional<String> username,
            @QueryParam("problemAlias") Optional<String> problemAlias,
            @QueryParam("page") @DefaultValue("1") int pageNumber) {

        String actorJid = actorChecker.check(authHeader);
        checkRequired("containerJid", containerJid);
        checkContainerFound(containerJid);

        boolean canManage = submissionRoleChecker.canManage(actorJid);

        Page<ItemSubmission> submissions = submissionStore.getSubmissions(
                containerJid,
                byUserJid(username),
                byProblemJid(containerJid, problemAlias),
                pageNumber,
                PAGE_SIZE);

        var userJids = Lists.transform(submissions.getPage(), ItemSubmission::getUserJid);
        var problemJids = Lists.transform(submissions.getPage(), ItemSubmission::getProblemJid);

        Map<String, Profile> profilesMap = profileStore.getProfiles(userJids);

        TrainingSubmissionConfig config = new TrainingSubmissionConfig.Builder()
                .canManage(canManage)
                .problemJids(problemJids)
                .build();

        Map<String, String> problemAliasesMap = getProblemAliasesMap(containerJid, problemJids);

        var itemJids = Lists.transform(submissions.getPage(), ItemSubmission::getItemJid);
        Map<String, BundleItem> itemsMap = problemService.getItems(problemJids, itemJids);
        Map<String, Integer> itemNumbersMap = itemsMap.entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        entry -> entry.getValue().getNumber().orElse(0)));
        Map<String, ItemType> itemTypesMap = itemsMap.entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        entry -> entry.getValue().getType()));

        return new TrainingItemSubmissionsResponse.Builder()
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
        checkContainerFound(data.getContainerJid());

        String problemJid = getProblemJidByAlias(data.getContainerJid(), data.getProblemAlias());
        problemService.checkProblemType(problemJid, ProblemType.BUNDLE);
        Item item = checkFound("Item", data.getItemJid(), problemService.getItem(problemJid, data.getItemJid()));

        if (data.getAnswer().trim().isEmpty()) {
            submissionStore.deleteSubmission(
                    data.getContainerJid(), problemJid, data.getItemJid(), actorJid);
        } else {
            Grading grading = itemSubmissionGraderRegistry
                    .get(item.getType())
                    .grade(item, data.getAnswer());

            ItemSubmission submission = submissionStore.upsertSubmission(
                    data.getContainerJid(),
                    problemJid,
                    data.getItemJid(),
                    data.getAnswer(),
                    grading,
                    actorJid);

            List<ItemSubmission> submissions = submissionStore.getLatestSubmissionsByUserForProblemInContainer(
                    data.getContainerJid(),
                    problemJid,
                    actorJid);

            Map<String, Optional<Grading>> itemGradingsMap = new HashMap<>();
            for (BundleItem bundleItem : problemService.getItems(problemJid)) {
                if (bundleItem.getNumber().isPresent()) {
                    itemGradingsMap.put(bundleItem.getJid(), Optional.empty());
                }
            }
            for (ItemSubmission s : submissions) {
                itemGradingsMap.put(s.getItemJid(), s.getGrading());
            }
            itemSubmissionConsumer.accept(submission, itemGradingsMap);
        }
    }

    @GET
    @Path("/answers")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public Map<String, ItemSubmission> getLatestItemSubmissions(
            @HeaderParam(AUTHORIZATION) Optional<AuthHeader> authHeader,
            @QueryParam("containerJid") String containerJid,
            @QueryParam("username") Optional<String> username,
            @QueryParam("problemAlias") String problemAlias) {

        String actorJid = actorChecker.check(authHeader);
        checkRequired("containerJid", containerJid);
        checkRequired("problemAlias", problemAlias);
        checkContainerFound(containerJid);

        boolean canManage = submissionRoleChecker.canManage(actorJid);
        String userJid = byUserJid(username).orElse(actorJid);
        checkAllowed(canManage || userJid.equals(actorJid));

        String problemJid = getProblemJidByAlias(containerJid, problemAlias);

        List<ItemSubmission> submissions = submissionStore.getLatestSubmissionsByUserForProblemInContainer(
                containerJid,
                problemJid,
                userJid);

        return submissions.stream()
                .map(ItemSubmission::withoutGrading)
                .collect(Collectors.toMap(ItemSubmission::getItemJid, Function.identity()));
    }

    @GET
    @Path("/summary")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public TrainingSubmissionSummaryResponse getItemSubmissionSummary(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @QueryParam("containerJid") String containerJid,
            @QueryParam("username") Optional<String> username,
            @QueryParam("problemAlias") Optional<String> problemAlias,
            @QueryParam("language") Optional<String> language) {

        String actorJid = actorChecker.check(authHeader);
        checkRequired("containerJid", containerJid);
        checkContainerFound(containerJid);

        boolean canManage = submissionRoleChecker.canManage(actorJid);
        String userJid = byUserJid(username).orElse(actorJid);
        checkAllowed(canManage || userJid.equals(actorJid));

        List<? extends ItemSubmission> submissions;
        List<String> problemJids;
        if (problemAlias.isPresent()) {
            String problemJid = getProblemJidByAlias(containerJid, problemAlias.get());
            problemJids = List.of(problemJid);
            submissions = submissionStore.getLatestSubmissionsByUserForProblemInContainer(containerJid, problemJid, userJid);
        } else {
            problemJids = TrainingSubmissionUtils.isProblemSet(containerJid)
                    ? problemSetProblemStore.getBundleProblemJids(containerJid)
                    : chapterProblemStore.getBundleProblemJids(containerJid);
            submissions = submissionStore.getLatestSubmissionsByUserInContainer(containerJid, userJid);
        }

        Map<String, ItemSubmission> submissionsByItemJid = submissions.stream()
                .collect(Collectors.toMap(ItemSubmission::getItemJid, Function.identity()));

        Map<String, String> problemAliasesMap = getProblemAliasesMap(containerJid, ImmutableSet.copyOf(problemJids));

        Map<String, List<String>> itemJidsByProblemJid = new HashMap<>();
        Map<String, ItemType> itemTypesByItemJid = new HashMap<>();

        for (String pJid : problemJids) {
            List<BundleItem> items = problemService.getItems(pJid).stream()
                    .filter(item -> item.getNumber().isPresent())
                    .collect(Collectors.toList());
            items.stream().forEach(item -> itemTypesByItemJid.put(item.getJid(), item.getType()));
            itemJidsByProblemJid.put(pJid, items.stream().map(BundleItem::getJid).collect(Collectors.toList()));
        }

        Map<String, String> problemNamesMap = problemService.getProblemNames(ImmutableSet.copyOf(problemJids), language);
        Profile profile = profileStore.getProfile(userJid);

        TrainingSubmissionConfig config = new TrainingSubmissionConfig.Builder()
                .canManage(canManage)
                .userJids(ImmutableList.of(userJid))
                .problemJids(problemJids)
                .build();

        return new TrainingSubmissionSummaryResponse.Builder()
                .profile(profile)
                .config(config)
                .itemJidsByProblemJid(itemJidsByProblemJid)
                .submissionsByItemJid(submissionsByItemJid)
                .itemTypesMap(itemTypesByItemJid)
                .problemAliasesMap(problemAliasesMap)
                .problemNamesMap(problemNamesMap)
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
        checkAllowed(submissionRoleChecker.canManage(actorJid));

        itemSubmissionRegrader.regradeSubmission(submission);
    }

    @POST
    @Path("/regrade")
    @UnitOfWork
    public void regradeItemSubmissions(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @QueryParam("containerJid") String containerJid,
            @QueryParam("username") Optional<String> username,
            @QueryParam("problemAlias") Optional<String> problemAlias) {

        String actorJid = actorChecker.check(authHeader);
        checkAllowed(submissionRoleChecker.canManage(actorJid));
        checkRequired("containerJid", containerJid);
        checkContainerFound(containerJid);

        itemSubmissionRegrader.regradeSubmissions(
                containerJid,
                byUserJid(username),
                byProblemJid(containerJid, problemAlias));
    }

    private void checkContainerFound(String containerJid) {
        if (TrainingSubmissionUtils.isProblemSet(containerJid)) {
            checkFound("Problem set", containerJid, problemSetStore.getProblemSetByJid(containerJid));
        } else {
            checkFound("Chapter", containerJid, chapterStore.getChapterByJid(containerJid));
        }
    }

    private Optional<String> byUserJid(Optional<String> username) {
        return username.map(u -> checkFound("User", u, userStore.translateUsernameToJid(u)));
    }

    private Optional<String> byProblemJid(String containerJid, Optional<String> problemAlias) {
        return problemAlias.map(alias -> getProblemJidByAlias(containerJid, alias));
    }

    private String getProblemJidByAlias(String containerJid, String problemAlias) {
        if (TrainingSubmissionUtils.isProblemSet(containerJid)) {
            return checkFound(
                    "Problem", problemAlias, problemSetProblemStore.getProblemByAlias(containerJid, problemAlias))
                    .getProblemJid();
        } else {
            return checkFound(
                    "Problem", problemAlias, chapterProblemStore.getProblemByAlias(containerJid, problemAlias))
                    .getProblemJid();
        }
    }

    private Map<String, String> getProblemAliasesMap(String containerJid, Collection<String> problemJids) {
        if (TrainingSubmissionUtils.isProblemSet(containerJid)) {
            return problemSetProblemStore.getProblemAliasesByJids(problemJids);
        } else {
            return chapterProblemStore.getProblemAliasesByJids(problemJids);
        }
    }
}

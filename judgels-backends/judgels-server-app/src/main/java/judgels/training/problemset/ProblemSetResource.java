package judgels.training.problemset;

import static com.google.common.base.Preconditions.checkArgument;
import static jakarta.ws.rs.core.HttpHeaders.AUTHORIZATION;
import static jakarta.ws.rs.core.MediaType.APPLICATION_JSON;
import static judgels.core.JudgelsRequestChecks.checkAllowed;
import static judgels.core.JudgelsRequestChecks.checkFound;
import static judgels.core.JudgelsRequestChecks.checkNameValid;
import static judgels.core.JudgelsRequestChecks.checkRequired;
import static judgels.core.JudgelsRequestChecks.checkSlugValid;

import com.google.common.collect.Collections2;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import judgels.api.profile.Profile;
import judgels.api.training.archive.Archive;
import judgels.api.training.problemset.ProblemSet;
import judgels.api.training.problemset.ProblemSetCreateData;
import judgels.api.training.problemset.ProblemSetProgress;
import judgels.api.training.problemset.ProblemSetStatsResponse;
import judgels.api.training.problemset.ProblemSetUpdateData;
import judgels.api.training.problemset.ProblemSetUserProgressesData;
import judgels.api.training.problemset.ProblemSetUserProgressesResponse;
import judgels.api.training.problemset.ProblemSetsResponse;
import judgels.api.training.problemset.problem.ProblemSetProblem;
import judgels.api.training.stats.ProblemProgress;
import judgels.core.JudgelsRequestChecks;
import judgels.core.api.AuthHeader;
import judgels.persistence.api.Page;
import judgels.profile.ProfileStore;
import judgels.session.ActorChecker;
import judgels.training.archive.ArchiveStore;
import judgels.training.problemset.problem.ProblemSetProblemStore;
import judgels.training.stats.StatsStore;
import judgels.user.UserStore;
import judgels.user.role.TrainingAdminRoleChecker;

@Path("/api/v2/problemsets")
public class ProblemSetResource {
    private static final int PAGE_SIZE = 20;

    @Inject protected ActorChecker actorChecker;
    @Inject protected TrainingAdminRoleChecker roleChecker;
    @Inject protected ProblemSetStore problemSetStore;
    @Inject protected ProblemSetProblemStore problemSetProblemStore;
    @Inject protected ArchiveStore archiveStore;
    @Inject protected StatsStore statsStore;
    @Inject protected ProfileStore profileStore;
    @Inject protected UserStore userStore;

    @Inject public ProblemSetResource() {}

    @GET
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ProblemSetsResponse getProblemSets(
            @HeaderParam(AUTHORIZATION) Optional<AuthHeader> authHeader,
            @QueryParam("archiveSlug") Optional<String> archiveSlug,
            @QueryParam("term") Optional<String> term,
            @QueryParam("page") @DefaultValue("1") int pageNumber) {

        String actorJid = actorChecker.check(authHeader);

        Optional<Archive> archive =
                archiveSlug.map(slug -> checkFound("Archive", slug, archiveStore.getArchiveBySlug(slug)));
        Optional<String> archiveJid = archive.map(Archive::getJid);

        Page<ProblemSet> problemSets = problemSetStore.getProblemSets(archiveJid, term, pageNumber, PAGE_SIZE);

        var archiveJids = Lists.transform(problemSets.getPage(), ProblemSet::getArchiveJid);
        Map<String, Archive> archivesMap = archiveStore.getArchivesByJids(archiveJids);
        Map<String, String> archiveSlugsMap = archivesMap.entrySet().stream()
                .collect(Collectors.toMap(e -> e.getKey(), e -> e.getValue().getSlug()));
        Map<String, String> archiveDescriptionsMap = archivesMap.entrySet().stream()
                .collect(Collectors.toMap(e -> e.getKey(), e -> e.getValue().getDescription()));

        var problemSetJids = Lists.transform(problemSets.getPage(), ProblemSet::getJid);
        Map<String, ProblemSetProgress> problemSetProgressesMap =
                statsStore.getProblemSetProgressesMap(actorJid, problemSetJids);

        String descriptions = "";
        for (String description : archiveDescriptionsMap.values()) {
            descriptions = descriptions.concat(description);
        }
        for (ProblemSet problemSet : problemSets.getPage()) {
            descriptions = descriptions.concat(problemSet.getDescription());
        }
        Map<String, Profile> profilesMap = profileStore.parseProfiles(descriptions);

        return new ProblemSetsResponse.Builder()
                .data(problemSets)
                .archiveSlugsMap(archiveSlugsMap)
                .archiveDescriptionsMap(archiveDescriptionsMap)
                .archiveName(archive.map(Archive::getName))
                .problemSetProgressesMap(problemSetProgressesMap)
                .profilesMap(profilesMap)
                .build();
    }

    @GET
    @Path("/{problemSetJid}/stats")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ProblemSetStatsResponse getProblemSetStats(
            @HeaderParam(AUTHORIZATION) Optional<AuthHeader> authHeader,
            @PathParam("problemSetJid") String problemSetJid) {

        String actorJid = actorChecker.check(authHeader);
        checkFound("Problem set", problemSetJid, problemSetStore.getProblemSetByJid(problemSetJid));

        ProblemSetProgress progress = statsStore
                .getProblemSetProgressesMap(actorJid, ImmutableSet.of(problemSetJid))
                .get(problemSetJid);
        return new ProblemSetStatsResponse.Builder()
                .progress(progress)
                .build();
    }

    @GET
    @Path("/slug/{problemSetSlug}")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ProblemSet getProblemSetBySlug(@PathParam("problemSetSlug") String problemSetSlug) {
        return checkFound("Problem set", problemSetSlug, problemSetStore.getProblemSetBySlug(problemSetSlug));
    }

    @GET
    @Path("/search")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ProblemSet searchProblemSet(@QueryParam("contestJid") String contestJid) {
        checkRequired("contestJid", contestJid);
        return checkFound("Problem set of contest", contestJid, problemSetStore.getProblemSetByContestJid(contestJid));
    }

    @POST
    @Path("/user-progresses")
    @Consumes(APPLICATION_JSON)
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ProblemSetUserProgressesResponse getProblemSetUserProgresses(ProblemSetUserProgressesData data) {
        checkArgument(data.getUsernames().size() <= 100, "Cannot get more than 100 users.");
        checkArgument(data.getProblemSetSlugs().size() <= 20, "Cannot get more than 20 problem sets.");

        Map<String, ProblemSet> problemSetsMap = problemSetStore.getProblemSetsBySlugs(data.getProblemSetSlugs());
        for (String slug : data.getProblemSetSlugs()) {
            checkFound("Problem set", slug, Optional.ofNullable(problemSetsMap.get(slug)));
        }

        var problemSetJids = Collections2.transform(problemSetsMap.values(), ProblemSet::getJid);
        Map<String, List<ProblemSetProblem>> problemsMap = problemSetProblemStore.getProblems(problemSetJids);
        Map<String, String> usernameToJidsMap = userStore.translateUsernamesToJids(data.getUsernames());

        var userJids = usernameToJidsMap.values();
        var problemJids = problemsMap
                .values()
                .stream()
                .flatMap(problems -> Lists.transform(problems, ProblemSetProblem::getProblemJid).stream())
                .collect(Collectors.toSet());
        Map<String, Map<String, ProblemProgress>> progressesMap =
                statsStore.getUserProblemProgressesMap(userJids, problemJids);

        Map<String, Map<String, Map<String, ProblemProgress>>> userProgressesMap = new LinkedHashMap<>();
        for (String username : data.getUsernames()) {
            String userJid = checkFound("User", username, Optional.ofNullable(usernameToJidsMap.get(username)));
            userProgressesMap.put(username, new LinkedHashMap<>());

            for (String problemSetSlug : data.getProblemSetSlugs()) {
                String problemSetJid = problemSetsMap.get(problemSetSlug).getJid();
                userProgressesMap.get(username).put(problemSetSlug, new LinkedHashMap<>());

                if (!progressesMap.containsKey(userJid)) {
                    continue;
                }

                for (ProblemSetProblem problem : problemsMap.get(problemSetJid)) {
                    if (progressesMap.get(userJid).containsKey(problem.getProblemJid())) {
                        userProgressesMap.get(username).get(problemSetSlug).put(
                                problem.getAlias(),
                                progressesMap.get(userJid).get(problem.getProblemJid()));
                    }
                }
            }
        }

        return new ProblemSetUserProgressesResponse.Builder()
                .userProgressesMap(userProgressesMap)
                .build();
    }

    @POST
    @Consumes(APPLICATION_JSON)
    @Produces(APPLICATION_JSON)
    @UnitOfWork
    public ProblemSet createProblemSet(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            ProblemSetCreateData data) {

        String actorJid = actorChecker.check(authHeader);
        checkAllowed(roleChecker.isAdmin(actorJid));
        checkSlugValid(data.getSlug());
        checkNameValid(data.getName());

        return problemSetStore.createProblemSet(data);
    }

    @POST
    @Path("/{problemSetJid}")
    @Consumes(APPLICATION_JSON)
    @Produces(APPLICATION_JSON)
    @UnitOfWork
    public ProblemSet updateProblemSet(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("problemSetJid") String problemSetJid,
            ProblemSetUpdateData data) {

        String actorJid = actorChecker.check(authHeader);
        ProblemSet problemSet = checkFound(
                "Problem set", problemSetJid, problemSetStore.getProblemSetByJid(problemSetJid));
        checkAllowed(roleChecker.isAdmin(actorJid));
        checkSlugValid(data.getSlug(), problemSet.getSlug());
        data.getName().ifPresent(JudgelsRequestChecks::checkNameValid);

        return problemSetStore.updateProblemSet(problemSetJid, data);
    }
}

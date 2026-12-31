package judgels.training.problemset.problem;

import static com.google.common.base.Preconditions.checkArgument;
import static jakarta.ws.rs.core.HttpHeaders.AUTHORIZATION;
import static jakarta.ws.rs.core.MediaType.APPLICATION_JSON;
import static judgels.core.JudgelsRequestChecks.checkAliasesValid;
import static judgels.core.JudgelsRequestChecks.checkAllowed;
import static judgels.core.JudgelsRequestChecks.checkFound;

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Lists;
import com.google.common.collect.Sets;
import io.dropwizard.hibernate.UnitOfWork;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.UriInfo;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import judgels.api.catalog.problem.ProblemErrors;
import judgels.api.catalog.problem.ProblemInfo;
import judgels.api.catalog.problem.ProblemMetadata;
import judgels.api.catalog.problem.ProblemType;
import judgels.api.catalog.problem.editorial.ProblemEditorialInfo;
import judgels.api.contest.ContestInfo;
import judgels.api.profile.Profile;
import judgels.api.training.problemset.ProblemSetErrors;
import judgels.api.training.problemset.problem.ProblemSetProblem;
import judgels.api.training.problemset.problem.ProblemSetProblemData;
import judgels.api.training.problemset.problem.ProblemSetProblemEditorialResponse;
import judgels.api.training.problemset.problem.ProblemSetProblemReportResponse;
import judgels.api.training.problemset.problem.ProblemSetProblemWorksheet;
import judgels.api.training.problemset.problem.ProblemSetProblemsResponse;
import judgels.api.training.stats.ProblemDifficulty;
import judgels.api.training.stats.ProblemProgress;
import judgels.api.training.stats.ProblemTopStats;
import judgels.catalog.problem.ProblemService;
import judgels.contest.ContestStore;
import judgels.core.api.AuthHeader;
import judgels.profile.ProfileStore;
import judgels.session.ActorChecker;
import judgels.training.problemset.ProblemSetStore;
import judgels.training.stats.ProblemDifficultyStore;
import judgels.training.stats.StatsStore;
import judgels.user.role.TrainingAdminRoleChecker;

@Path("/api/v2/problemsets/{problemSetJid}/problems")
public class ProblemSetProblemResource {
    @Inject protected ActorChecker actorChecker;
    @Inject protected TrainingAdminRoleChecker roleChecker;
    @Inject protected ProblemSetStore problemSetStore;
    @Inject protected ProblemSetProblemStore problemStore;
    @Inject protected ProblemDifficultyStore difficultyStore;
    @Inject protected StatsStore statsStore;
    @Inject protected ProfileStore profileStore;
    @Inject protected ProblemService problemService;
    @Inject protected ContestStore contestStore;

    @Inject public ProblemSetProblemResource() {}

    @GET
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ProblemSetProblemsResponse getProblems(
            @HeaderParam(AUTHORIZATION) Optional<AuthHeader> authHeader,
            @PathParam("problemSetJid") String problemSetJid) {

        String actorJid = actorChecker.check(authHeader);
        checkFound("Problem set", problemSetJid, problemSetStore.getProblemSetByJid(problemSetJid));

        List<ProblemSetProblem> problems = problemStore.getProblems(problemSetJid);

        var problemJids = Lists.transform(problems, ProblemSetProblem::getProblemJid);
        var contestJids = problems.stream()
                .map(ProblemSetProblem::getContestJids)
                .flatMap(List::stream)
                .collect(Collectors.toSet());

        return new ProblemSetProblemsResponse.Builder()
                .data(problems)
                .problemsMap(problemService.getProblems(problemJids))
                .problemMetadatasMap(problemService.getProblemMetadatas(problemJids))
                .problemDifficultiesMap(difficultyStore.getProblemDifficultiesMap(problemJids))
                .problemProgressesMap(statsStore.getProblemProgressesMap(actorJid, problemJids))
                .contestsMap(roleChecker.isAdmin(actorJid)
                        ? contestStore.getContestInfosByJids(contestJids)
                        : ImmutableMap.of())
                .build();
    }

    @GET
    @Path("/{problemAlias}")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ProblemSetProblem getProblem(
            @HeaderParam(AUTHORIZATION) Optional<AuthHeader> authHeader,
            @PathParam("problemSetJid") String problemSetJid,
            @PathParam("problemAlias") String problemAlias) {

        actorChecker.check(authHeader);
        checkFound("Problem set", problemSetJid, problemSetStore.getProblemSetByJid(problemSetJid));

        return checkFound("Problem", problemAlias, problemStore.getProblemByAlias(problemSetJid, problemAlias));
    }

    @GET
    @Path("/{problemAlias}/worksheet")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ProblemSetProblemWorksheet getProblemWorksheet(
            @Context HttpServletRequest req,
            @Context UriInfo uriInfo,
            @HeaderParam(AUTHORIZATION) Optional<AuthHeader> authHeader,
            @PathParam("problemSetJid") String problemSetJid,
            @PathParam("problemAlias") String problemAlias,
            @QueryParam("language") Optional<String> language) {

        actorChecker.check(authHeader);
        checkFound("Problem set", problemSetJid, problemSetStore.getProblemSetByJid(problemSetJid));

        ProblemSetProblem problem = checkFound(
                "Problem", problemAlias, problemStore.getProblemByAlias(problemSetJid, problemAlias));
        String problemJid = problem.getProblemJid();
        ProblemInfo problemInfo = problemService.getProblem(problemJid);

        Optional<String> reasonNotAllowedToSubmit = authHeader.isPresent()
                ? Optional.empty()
                : Optional.of("You must log in to submit.");

        if (problemInfo.getType() == ProblemType.PROGRAMMING) {
            return new judgels.api.training.problemset.problem.programming.ProblemSetProblemWorksheet.Builder()
                    .defaultLanguage(problemInfo.getDefaultLanguage())
                    .languages(problemInfo.getTitlesByLanguage().keySet())
                    .problem(problem)
                    .worksheet(new judgels.api.catalog.problem.programming.ProblemWorksheet.Builder()
                            .from(problemService.getProgrammingProblemWorksheet(req, uriInfo, problemJid, language))
                            .reasonNotAllowedToSubmit(reasonNotAllowedToSubmit)
                            .build())
                    .build();
        } else {
            return new judgels.api.training.problemset.problem.bundle.ProblemSetProblemWorksheet.Builder()
                    .defaultLanguage(problemInfo.getDefaultLanguage())
                    .languages(problemInfo.getTitlesByLanguage().keySet())
                    .problem(problem)
                    .worksheet(new judgels.api.catalog.problem.bundle.ProblemWorksheet.Builder()
                            .from(problemService.getBundleProblemWorksheetWithoutAnswerKey(req, uriInfo, problemJid, language))
                            .reasonNotAllowedToSubmit(reasonNotAllowedToSubmit)
                            .build())
                    .build();
        }
    }

    @GET
    @Path("/{problemAlias}/report")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ProblemSetProblemReportResponse getProblemReport(
            @HeaderParam(AUTHORIZATION) Optional<AuthHeader> authHeader,
            @PathParam("problemSetJid") String problemSetJid,
            @PathParam("problemAlias") String problemAlias) {

        String actorJid = actorChecker.check(authHeader);
        checkFound("Problem set", problemSetJid, problemSetStore.getProblemSetByJid(problemSetJid));

        ProblemSetProblem problem = checkFound(
                "Problem", problemAlias, problemStore.getProblemByAlias(problemSetJid, problemAlias));
        String problemJid = problem.getProblemJid();
        Set<String> problemJids = ImmutableSet.of(problemJid);

        ProblemMetadata metadata = problemService.getProblemMetadata(problem.getProblemJid());
        ProblemDifficulty difficulty = difficultyStore.getProblemDifficultiesMap(problemJids).get(problemJid);
        ProblemTopStats topStats = statsStore.getProblemTopStats(problemJid);
        ProblemProgress progress = statsStore.getProblemProgressesMap(actorJid, problemJids).get(problemJid);

        Map<String, ContestInfo> contestsMap = contestStore.getContestInfosByJids(ImmutableSet.copyOf(problem.getContestJids()));
        List<ContestInfo> contests = problem.getContestJids().stream()
                .filter(contestsMap::containsKey)
                .map(contestsMap::get)
                .collect(Collectors.toList());

        Set<String> userJids = new HashSet<>();
        metadata.getSettersMap().values().forEach(userJids::addAll);
        topStats.getTopUsersByScore().forEach(e -> userJids.add(e.getUserJid()));
        topStats.getTopUsersByTime().forEach(e -> userJids.add(e.getUserJid()));
        topStats.getTopUsersByMemory().forEach(e -> userJids.add(e.getUserJid()));
        Map<String, Profile> profilesMap = profileStore.getProfiles(userJids);

        return new ProblemSetProblemReportResponse.Builder()
                .metadata(metadata)
                .difficulty(difficulty)
                .topStats(topStats)
                .progress(progress)
                .contests(contests)
                .profilesMap(profilesMap)
                .build();
    }

    @GET
    @Path("/{problemAlias}/editorial")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ProblemSetProblemEditorialResponse getProblemEditorial(
            @Context HttpServletRequest req,
            @Context UriInfo uriInfo,
            @PathParam("problemSetJid") String problemSetJid,
            @PathParam("problemAlias") String problemAlias,
            @QueryParam("language") Optional<String> language) {

        checkFound("Problem set", problemSetJid, problemSetStore.getProblemSetByJid(problemSetJid));

        ProblemSetProblem problem = checkFound(
                "Problem", problemAlias, problemStore.getProblemByAlias(problemSetJid, problemAlias));
        ProblemEditorialInfo editorial = problemService
                .getProblemEditorial(req, uriInfo, problem.getProblemJid(), language)
                .orElseThrow(() -> new NotFoundException("The problem has no editorial."));
        return new ProblemSetProblemEditorialResponse.Builder()
                .editorial(editorial)
                .build();
    }

    @PUT
    @Consumes(APPLICATION_JSON)
    @UnitOfWork
    public void setProblems(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("problemSetJid") String problemSetJid,
            List<ProblemSetProblemData> data) {

        String actorJid = actorChecker.check(authHeader);
        checkFound("Problem set", problemSetJid, problemSetStore.getProblemSetByJid(problemSetJid));
        checkAllowed(roleChecker.isAdmin(actorJid));

        Set<String> aliases = data.stream().map(ProblemSetProblemData::getAlias).collect(Collectors.toSet());
        Set<String> slugs = data.stream().map(ProblemSetProblemData::getSlug).collect(Collectors.toSet());

        checkArgument(data.size() <= 100, "Cannot set more than 100 problems.");
        checkAliasesValid(aliases);
        checkArgument(aliases.size() == data.size(), "Problem aliases must be unique");
        checkArgument(slugs.size() == data.size(), "Problem slugs must be unique");

        Map<String, String> slugToJidMap = problemService.translateAllowedProblemSlugsToJids(actorJid, slugs);

        Set<String> notAllowedSlugs = Sets.difference(slugs, slugToJidMap.keySet());
        if (!notAllowedSlugs.isEmpty()) {
            throw ProblemSetErrors.problemSlugsNotAllowed(new TreeSet<>(notAllowedSlugs));
        }

        Set<String> mismatchedSlugs = data.stream()
                .filter(p -> p.getType().isPresent())
                .filter(p -> p.getType().get() != problemService.getProblemType(slugToJidMap.get(p.getSlug())))
                .map(ProblemSetProblemData::getSlug)
                .collect(Collectors.toCollection(TreeSet::new));
        if (!mismatchedSlugs.isEmpty()) {
            throw ProblemErrors.typesMismatched(mismatchedSlugs);
        }

        Set<String> contestSlugs = data.stream()
                .map(ProblemSetProblemData::getContestSlugs)
                .flatMap(List::stream)
                .collect(Collectors.toSet());

        Map<String, String> contestSlugToJidMap = contestStore.translateSlugsToJids(contestSlugs);

        Set<String> notAllowedContestSlugs = data.stream()
                .map(ProblemSetProblemData::getContestSlugs)
                .flatMap(List::stream)
                .filter(slug -> !contestSlugToJidMap.containsKey(slug))
                .collect(Collectors.toSet());

        if (!notAllowedContestSlugs.isEmpty()) {
            throw ProblemSetErrors.contestSlugsNotAllowed(notAllowedContestSlugs);
        }

        List<ProblemSetProblem> setData = data.stream().map(p ->
                new ProblemSetProblem.Builder()
                        .alias(p.getAlias())
                        .problemJid(slugToJidMap.get(p.getSlug()))
                        .type(problemService.getProblemType(slugToJidMap.get(p.getSlug())))
                        .contestJids(p.getContestSlugs().stream()
                                .filter(contestSlugToJidMap::containsKey)
                                .map(contestSlugToJidMap::get)
                                .collect(Collectors.toList()))
                        .build())
                .collect(Collectors.toList());

        Map<String, Boolean> problemVisibilitiesMap = problemStore.setProblems(problemSetJid, setData);
        problemService.setProblemVisibilityTagsByJids(problemVisibilitiesMap);
    }
}

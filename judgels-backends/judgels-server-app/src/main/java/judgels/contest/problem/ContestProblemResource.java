package judgels.contest.problem;

import static com.google.common.base.Preconditions.checkArgument;
import static jakarta.ws.rs.core.HttpHeaders.AUTHORIZATION;
import static jakarta.ws.rs.core.MediaType.APPLICATION_JSON;
import static judgels.core.JudgelsRequestChecks.checkAliasesValid;
import static judgels.core.JudgelsRequestChecks.checkAllowed;
import static judgels.core.JudgelsRequestChecks.checkFound;
import static judgels.session.Actors.GUEST;

import com.google.common.collect.Lists;
import io.dropwizard.hibernate.UnitOfWork;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.UriInfo;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import judgels.api.catalog.problem.ProblemInfo;
import judgels.api.catalog.problem.ProblemType;
import judgels.api.catalog.problem.programming.ProblemSubmissionConfig;
import judgels.api.contest.Contest;
import judgels.api.contest.ContestErrors;
import judgels.api.contest.problem.ContestProblem;
import judgels.api.contest.problem.ContestProblemConfig;
import judgels.api.contest.problem.ContestProblemData;
import judgels.api.contest.problem.ContestProblemsResponse;
import judgels.catalog.problem.ProblemService;
import judgels.contest.ContestStore;
import judgels.contest.log.ContestLogger;
import judgels.contest.module.ContestModuleStore;
import judgels.contest.submission.programming.ContestSubmissionStore;
import judgels.core.api.AuthHeader;
import judgels.grading.api.LanguageRestriction;
import judgels.session.ActorChecker;
import judgels.submission.programming.SubmissionStore;

@Path("/api/v2/contests/{contestJid}/problems")
public class ContestProblemResource {
    @Inject protected ActorChecker actorChecker;
    @Inject protected ContestProblemRoleChecker roleChecker;
    @Inject protected ContestLogger contestLogger;
    @Inject protected ContestStore contestStore;
    @Inject protected ContestProblemStore problemStore;
    @Inject protected ContestModuleStore moduleStore;
    @Inject @ContestSubmissionStore protected SubmissionStore submissionStore;
    @Inject protected ProblemService problemService;

    @Inject public ContestProblemResource() {}

    @PUT
    @Consumes(APPLICATION_JSON)
    @UnitOfWork
    public void setProblems(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("contestJid") String contestJid,
            List<ContestProblemData> data) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(roleChecker.canManage(actorJid, contest));

        Set<String> aliases = data.stream().map(ContestProblemData::getAlias).collect(Collectors.toSet());
        Set<String> slugs = data.stream().map(ContestProblemData::getSlug).collect(Collectors.toSet());

        checkArgument(data.size() <= 100, "Cannot set more than 100 problems.");
        checkAliasesValid(aliases);
        checkArgument(aliases.size() == data.size(), "Problem aliases must be unique");
        checkArgument(slugs.size() == data.size(), "Problem slugs must be unique");

        Map<String, String> slugToJidMap = problemService.translateAllowedProblemSlugsToJids(actorJid, slugs);

        Set<String> notAllowedSlugs = data.stream()
                .map(ContestProblemData::getSlug)
                .filter(slug -> !slugToJidMap.containsKey(slug))
                .collect(Collectors.toSet());

        if (!notAllowedSlugs.isEmpty()) {
            throw ContestErrors.problemSlugsNotAllowed(notAllowedSlugs);
        }

        List<ContestProblem> setData = data.stream().map(problem ->
                new ContestProblem.Builder()
                        .alias(problem.getAlias())
                        .problemJid(slugToJidMap.get(problem.getSlug()))
                        .status(problem.getStatus())
                        .submissionsLimit(problem.getSubmissionsLimit())
                        .points(problem.getPoints().orElse(0))
                        .build())
                .collect(Collectors.toList());

        problemStore.setProblems(contestJid, setData);

        contestLogger.log(contestJid, "SET_PROBLEMS");
    }

    @GET
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ContestProblemsResponse getProblems(
            @HeaderParam(AUTHORIZATION) Optional<AuthHeader> authHeader,
            @PathParam("contestJid") String contestJid) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(roleChecker.canView(actorJid, contest));

        List<ContestProblem> problems = problemStore.getProblems(contestJid);

        var problemJids = Lists.transform(problems, ContestProblem::getProblemJid);
        Map<String, ProblemInfo> problemsMap = problemService.getProblems(problemJids);
        Map<String, Long> totalSubmissionsMap =
                submissionStore.getTotalSubmissionsMap(contestJid, actorJid, problemJids);

        boolean canManage = roleChecker.canManage(actorJid, contest);
        ContestProblemConfig config = new ContestProblemConfig.Builder()
                .canManage(canManage)
                .build();

        if (!canManage && !roleChecker.canView(GUEST, contest)) {
            // hide slugs in non-public contests from non-managers.
            problemsMap = problemsMap.entrySet().stream()
                    .collect(Collectors.toMap(
                            e -> e.getKey(),
                            e -> new ProblemInfo.Builder()
                                    .from(e.getValue())
                                    .slug(Optional.empty())
                                    .build()));
        }

        contestLogger.log(contestJid, "OPEN_PROBLEMS");

        return new ContestProblemsResponse.Builder()
                .data(problems)
                .problemsMap(problemsMap)
                .totalSubmissionsMap(totalSubmissionsMap)
                .config(config)
                .build();
    }

    @GET
    @Path("/{problemAlias}/programming/worksheet")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public judgels.api.contest.problem.programming.ContestProblemWorksheet getProgrammingProblemWorksheet(
            @Context HttpServletRequest req,
            @Context UriInfo uriInfo,
            @HeaderParam(AUTHORIZATION) Optional<AuthHeader> authHeader,
            @PathParam("contestJid") String contestJid,
            @PathParam("problemAlias") String problemAlias,
            @QueryParam("language") Optional<String> language) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(roleChecker.canView(actorJid, contest));

        ContestProblem problem = checkFound(
                "Problem", problemAlias, problemStore.getProblemByAlias(contestJid, problemAlias));
        String problemJid = problem.getProblemJid();
        ProblemInfo problemInfo = problemService.getProblem(problemJid);

        problemService.checkProblemType(problemJid, ProblemType.PROGRAMMING);

        long totalSubmissions = submissionStore.getTotalSubmissions(contestJid, actorJid, problemJid);

        Optional<String> reasonNotAllowedToSubmit =
                roleChecker.canSubmit(actorJid, contest, problem, totalSubmissions);

        judgels.api.catalog.problem.programming.ProblemWorksheet worksheet =
                problemService.getProgrammingProblemWorksheet(req, uriInfo, problemJid, language);

        LanguageRestriction contestGradingLanguageRestriction =
                moduleStore.getStyleModuleConfig(contestJid, contest.getStyle()).getGradingLanguageRestriction();
        LanguageRestriction problemGradingLanguageRestriction =
                worksheet.getSubmissionConfig().getGradingLanguageRestriction();
        LanguageRestriction combinedGradingLanguageRestriction =
                LanguageRestriction.combine(contestGradingLanguageRestriction, problemGradingLanguageRestriction);

        judgels.api.catalog.problem.programming.ProblemWorksheet finalWorksheet = new judgels.api.catalog.problem.programming.ProblemWorksheet.Builder()
                .from(worksheet)
                .submissionConfig(new ProblemSubmissionConfig.Builder()
                        .from(worksheet.getSubmissionConfig())
                        .gradingLanguageRestriction(combinedGradingLanguageRestriction)
                        .build())
                .reasonNotAllowedToSubmit(reasonNotAllowedToSubmit)
                .build();

        contestLogger.log(contestJid, "OPEN_PROBLEM", null, problemJid);

        return new judgels.api.contest.problem.programming.ContestProblemWorksheet.Builder()
                .defaultLanguage(problemInfo.getDefaultLanguage())
                .languages(problemInfo.getTitlesByLanguage().keySet())
                .problem(problem)
                .totalSubmissions(totalSubmissions)
                .worksheet(finalWorksheet)
                .build();
    }

    @GET
    @Path("/{problemAlias}/bundle/worksheet")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public judgels.api.contest.problem.bundle.ContestProblemWorksheet getBundleProblemWorksheet(
            @Context HttpServletRequest req,
            @Context UriInfo uriInfo,
            @HeaderParam(AUTHORIZATION) Optional<AuthHeader> authHeader,
            @PathParam("contestJid") String contestJid,
            @PathParam("problemAlias") String problemAlias,
            @QueryParam("language") Optional<String> language) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(roleChecker.canView(actorJid, contest));

        ContestProblem problem = checkFound(
                "Problem", problemAlias, problemStore.getProblemByAlias(contestJid, problemAlias));
        String problemJid = problem.getProblemJid();
        ProblemInfo problemInfo = problemService.getProblem(problemJid);

        problemService.checkProblemType(problemJid, ProblemType.BUNDLE);

        long totalSubmissions = submissionStore.getTotalSubmissions(contestJid, actorJid, problemJid);

        Optional<String> reasonNotAllowedToSubmit =
                roleChecker.canSubmit(actorJid, contest, problem, totalSubmissions);

        judgels.api.catalog.problem.bundle.ProblemWorksheet worksheet =
                problemService.getBundleProblemWorksheetWithoutAnswerKey(req, uriInfo, problemJid, language);

        judgels.api.catalog.problem.bundle.ProblemWorksheet
                finalWorksheet = new judgels.api.catalog.problem.bundle.ProblemWorksheet.Builder()
                .from(worksheet)
                .reasonNotAllowedToSubmit(reasonNotAllowedToSubmit)
                .build();

        contestLogger.log(contestJid, "OPEN_PROBLEM", null, problemJid);

        return new judgels.api.contest.problem.bundle.ContestProblemWorksheet.Builder()
                .defaultLanguage(problemInfo.getDefaultLanguage())
                .languages(problemInfo.getTitlesByLanguage().keySet())
                .problem(problem)
                .totalSubmissions(totalSubmissions)
                .worksheet(finalWorksheet)
                .build();
    }
}

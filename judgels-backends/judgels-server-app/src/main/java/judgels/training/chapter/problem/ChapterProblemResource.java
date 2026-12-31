package judgels.training.chapter.problem;

import static com.google.common.base.Preconditions.checkArgument;
import static jakarta.ws.rs.core.HttpHeaders.AUTHORIZATION;
import static jakarta.ws.rs.core.MediaType.APPLICATION_JSON;
import static judgels.core.JudgelsRequestChecks.checkAliasesValid;
import static judgels.core.JudgelsRequestChecks.checkAllowed;
import static judgels.core.JudgelsRequestChecks.checkFound;

import com.google.common.collect.Lists;
import com.google.common.collect.Sets;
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
import java.util.TreeSet;
import java.util.stream.Collectors;
import judgels.api.catalog.problem.ProblemErrors;
import judgels.api.catalog.problem.ProblemInfo;
import judgels.api.catalog.problem.ProblemType;
import judgels.api.catalog.problem.editorial.ProblemEditorialInfo;
import judgels.api.submission.programming.Submission;
import judgels.api.training.chapter.problem.ChapterProblem;
import judgels.api.training.chapter.problem.ChapterProblemData;
import judgels.api.training.chapter.problem.ChapterProblemWorksheet;
import judgels.api.training.chapter.problem.ChapterProblemsResponse;
import judgels.api.training.stats.ProblemProgress;
import judgels.catalog.problem.ProblemService;
import judgels.core.api.AuthHeader;
import judgels.grading.api.SubmissionSource;
import judgels.grading.api.Verdict;
import judgels.session.ActorChecker;
import judgels.submission.programming.SubmissionSourceBuilder;
import judgels.submission.programming.SubmissionStore;
import judgels.training.chapter.ChapterErrors;
import judgels.training.chapter.ChapterNavigationStore;
import judgels.training.chapter.ChapterStore;
import judgels.training.problemset.problem.ProblemSetProblemStore;
import judgels.training.stats.StatsStore;
import judgels.training.submission.programming.TrainingSubmissionSourceBuilder;
import judgels.training.submission.programming.TrainingSubmissionStore;
import judgels.user.role.TrainingAdminRoleChecker;

@Path("/api/v2/chapters/{chapterJid}/problems")
public class ChapterProblemResource {
    @Inject protected ActorChecker actorChecker;
    @Inject protected TrainingAdminRoleChecker roleChecker;
    @Inject protected ChapterStore chapterStore;
    @Inject protected ChapterNavigationStore navigationStore;
    @Inject protected ChapterProblemStore chapterProblemStore;
    @Inject protected ProblemSetProblemStore problemSetProblemStore;
    @Inject protected StatsStore statsStore;
    @Inject @TrainingSubmissionStore protected SubmissionStore submissionStore;
    @Inject @TrainingSubmissionSourceBuilder protected SubmissionSourceBuilder submissionSourceBuilder;
    @Inject protected ProblemService problemService;

    @Inject public ChapterProblemResource() {}

    @PUT
    @Consumes(APPLICATION_JSON)
    @UnitOfWork
    public void setProblems(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("chapterJid") String chapterJid,
            List<ChapterProblemData> data) {

        String actorJid = actorChecker.check(authHeader);
        checkFound("Chapter", chapterJid, chapterStore.getChapterByJid(chapterJid));
        checkAllowed(roleChecker.isAdmin(actorJid));

        Set<String> aliases = data.stream().map(ChapterProblemData::getAlias).collect(Collectors.toSet());
        Set<String> slugs = data.stream().map(ChapterProblemData::getSlug).collect(Collectors.toSet());

        checkArgument(data.size() <= 100, "Cannot set more than 100 problems.");
        checkAliasesValid(aliases);
        checkArgument(aliases.size() == data.size(), "Problem aliases must be unique");
        checkArgument(slugs.size() == data.size(), "Problem slugs must be unique");

        Map<String, String> slugToJidMap = problemService.translateAllowedProblemSlugsToJids(actorJid, slugs);

        Set<String> notAllowedSlugs = Sets.difference(slugs, slugToJidMap.keySet());
        if (!notAllowedSlugs.isEmpty()) {
            throw ChapterErrors.problemSlugsNotAllowed(new TreeSet<>(notAllowedSlugs));
        }

        // A problem can be in one chapter only.
        Set<String> usedProblemJids =
                chapterProblemStore.getProblemJidsInOtherChapters(chapterJid, slugToJidMap.values());
        if (!usedProblemJids.isEmpty()) {
            throw ChapterErrors.problemSlugsAlreadyUsed(slugs.stream()
                    .filter(slug -> usedProblemJids.contains(slugToJidMap.get(slug)))
                    .collect(Collectors.toCollection(TreeSet::new)));
        }

        Set<String> mismatchedSlugs = data.stream()
                .filter(p -> p.getType().isPresent())
                .filter(p -> p.getType().get() != problemService.getProblemType(slugToJidMap.get(p.getSlug())))
                .map(ChapterProblemData::getSlug)
                .collect(Collectors.toCollection(TreeSet::new));
        if (!mismatchedSlugs.isEmpty()) {
            throw ProblemErrors.typesMismatched(mismatchedSlugs);
        }

        List<ChapterProblem> setData = data.stream().map(problem ->
                new ChapterProblem.Builder()
                        .alias(problem.getAlias())
                        .problemJid(slugToJidMap.get(problem.getSlug()))
                        .type(problemService.getProblemType(slugToJidMap.get(problem.getSlug())))
                        .build())
                .collect(Collectors.toList());

        chapterProblemStore.setProblems(chapterJid, setData);
    }

    @GET
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ChapterProblemsResponse getProblems(
            @HeaderParam(AUTHORIZATION) Optional<AuthHeader> authHeader,
            @PathParam("chapterJid") String chapterJid) {

        String actorJid = actorChecker.check(authHeader);
        checkFound("Chapter", chapterJid, chapterStore.getChapterByJid(chapterJid));

        List<ChapterProblem> problems = chapterProblemStore.getProblems(chapterJid);

        var problemJids = Lists.transform(problems, ChapterProblem::getProblemJid);
        Map<String, ProblemInfo> problemsMap = problemService.getProblems(problemJids);
        Map<String, List<List<String>>> problemSetProblemPathsMap = problemSetProblemStore.getProblemSetProblemPathsMap(problemJids);
        Map<String, ProblemProgress> problemProgressesMap = statsStore.getProblemProgressesMap(actorJid, problemJids);

        return new ChapterProblemsResponse.Builder()
                .data(problems)
                .problemsMap(problemsMap)
                .problemSetProblemPathsMap(problemSetProblemPathsMap)
                .problemProgressesMap(problemProgressesMap)
                .build();
    }

    @GET
    @Path("/{problemAlias}/worksheet")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ChapterProblemWorksheet getProblemWorksheet(
            @Context HttpServletRequest req,
            @Context UriInfo uriInfo,
            @HeaderParam(AUTHORIZATION) Optional<AuthHeader> authHeader,
            @PathParam("chapterJid") String chapterJid,
            @PathParam("problemAlias") String problemAlias,
            @QueryParam("language") Optional<String> language) {

        String actorJid = actorChecker.check(authHeader);
        checkFound("Chapter", chapterJid, chapterStore.getChapterByJid(chapterJid));

        ChapterProblem problem = checkFound(
                "Problem", problemAlias, chapterProblemStore.getProblemByAlias(chapterJid, problemAlias));
        String problemJid = problem.getProblemJid();
        ProblemInfo problemInfo = problemService.getProblem(problemJid);

        Optional<String> reasonNotAllowedToSubmit = authHeader.isPresent()
                ? Optional.empty()
                : Optional.of("You must log in to submit.");

        List<Optional<String>> previousAndNextPaths =
                navigationStore.getPreviousAndNextPathsForProblem(chapterJid, problemAlias);
        List<List<String>> problemSetProblemPaths = problemSetProblemStore.getProblemSetProblemPaths(problemJid);
        ProblemProgress progress = statsStore.getProblemProgressesMap(actorJid, Set.of(problemJid)).get(problemJid);
        Optional<ProblemEditorialInfo> editorial = progress.getVerdict().equals(Verdict.ACCEPTED.getCode())
                ? problemService.getProblemEditorial(req, uriInfo, problemJid, language)
                : Optional.empty();

        if (problemInfo.getType() == ProblemType.PROGRAMMING) {
            Optional<Submission> lastSubmission = Optional.empty();
            Optional<SubmissionSource> lastSubmissionSource = Optional.empty();

            Optional<Submission> submission = submissionStore.getLatestSubmission(Optional.of(chapterJid), Optional.of(actorJid), Optional.of(problemJid));
            if (submission.isPresent()) {
                lastSubmission = submissionStore.getSubmissionById(submission.get().getId());
                lastSubmissionSource = Optional.of(submissionSourceBuilder.fromPastSubmission(submission.get().getJid(), true));
            }

            return new judgels.api.training.chapter.problem.programming.ChapterProblemWorksheet.Builder()
                    .defaultLanguage(problemInfo.getDefaultLanguage())
                    .languages(problemInfo.getTitlesByLanguage().keySet())
                    .problem(problem)
                    .previousResourcePath(previousAndNextPaths.get(0))
                    .nextResourcePath(previousAndNextPaths.get(1))
                    .worksheet(new judgels.api.catalog.problem.programming.ProblemWorksheet.Builder()
                            .from(problemService.getProgrammingProblemWorksheet(req, uriInfo, problemJid, language))
                            .reasonNotAllowedToSubmit(reasonNotAllowedToSubmit)
                            .build())
                    .skeletons(problemService.getProgrammingProblemSkeletons(problemJid))
                    .lastSubmission(lastSubmission)
                    .lastSubmissionSource(lastSubmissionSource)
                    .problemSetProblemPaths(problemSetProblemPaths)
                    .progress(progress)
                    .editorial(editorial)
                    .build();
        } else {
            return new judgels.api.training.chapter.problem.bundle.ChapterProblemWorksheet.Builder()
                    .defaultLanguage(problemInfo.getDefaultLanguage())
                    .languages(problemInfo.getTitlesByLanguage().keySet())
                    .problem(problem)
                    .previousResourcePath(previousAndNextPaths.get(0))
                    .nextResourcePath(previousAndNextPaths.get(1))
                    .worksheet(new judgels.api.catalog.problem.bundle.ProblemWorksheet.Builder()
                            .from(problemService.getBundleProblemWorksheetWithoutAnswerKey(req, uriInfo, problemJid, language))
                            .reasonNotAllowedToSubmit(reasonNotAllowedToSubmit)
                            .build())
                    .progress(progress)
                    .editorial(editorial)
                    .build();
        }
    }
}

package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.awaitility.Awaitility.await;

import java.util.List;
import java.util.Map;
import judgels.api.catalog.lesson.Lesson;
import judgels.api.catalog.lesson.LessonStatement;
import judgels.api.catalog.lesson.version.LessonVersionCommitData;
import judgels.api.contest.Contest;
import judgels.api.contest.ContestInfo;
import judgels.api.submission.programming.Submission;
import judgels.api.submission.programming.SubmissionWithSource;
import judgels.api.training.chapter.Chapter;
import judgels.api.training.chapter.ChapterProgress;
import judgels.api.training.course.Course;
import judgels.api.training.course.CourseProgress;
import judgels.api.training.course.chapter.CourseChapterUserProgressesData;
import judgels.api.training.problemset.ProblemSet;
import judgels.api.training.problemset.ProblemSetProgress;
import judgels.api.training.problemset.ProblemSetUserProgressesData;
import judgels.api.training.problemset.problem.ProblemSetProblemData;
import judgels.api.training.stats.ProblemProgress;
import judgels.api.training.stats.ProblemStats;
import judgels.api.training.stats.ProblemTopStatsEntry;
import judgels.api.training.stats.UserStats;
import judgels.api.training.stats.UserTopStatsEntry;
import judgels.client.LessonStatementClient;
import judgels.client.LessonVersionClient;
import judgels.client.TrainingSubmissionClient;
import judgels.client.TrainingUserStatsClient;
import judgels.grading.api.Verdict;
import org.junit.jupiter.api.Test;

/** Follows users through a course and a problem set, the way they use the training pages. */
class TrainingFlowIntegrationTests extends BaseTrainingApiIntegrationTests {
    private final TrainingSubmissionClient submissionClient = createClient(TrainingSubmissionClient.class);
    private final TrainingUserStatsClient userStatsClient = createClient(TrainingUserStatsClient.class);

    @Test
    void learn_from_course() {
        // The admin prepares a course, with a chapter of two lessons and two problems.

        updateLessonStatement(lesson1, "Variables", "<p>A variable has a name.</p>");
        updateProblemStatement(ADMIN, problem1, "Add Two Numbers", "text");
        createProblemEditorial(ADMIN, problem1);

        Course course = createCourse("basic");
        Chapter chapter = createChapter("introduction");
        courseChapterClient.setChapters(adminToken, course.getJid(), List.of(
                courseChapterData("01", chapter.getSlug())));
        chapterLessonClient.setLessons(adminToken, chapter.getJid(), List.of(
                chapterLessonData("X", LESSON_1_SLUG),
                chapterLessonData("Y", LESSON_2_SLUG)));
        chapterProblemClient.setProblems(adminToken, chapter.getJid(), List.of(
                chapterProblemData("A", PROBLEM_1_SLUG),
                chapterProblemData("B", PROBLEM_2_SLUG)));

        // Even a guest can read it, but has to log in to submit.

        var lesson = chapterLessonClient.getLessonStatement(tokenOf(GUEST), chapter.getJid(), "X");
        assertThat(lesson.getStatement().getTitle()).isEqualTo("Variables");
        assertThat(lesson.getStatement().getText()).isEqualTo("<p>A variable has a name.</p>");
        assertThat(lesson.getPreviousResourcePath()).isEmpty();
        assertThat(lesson.getNextResourcePath()).contains("/lessons/Y");
        assertThat(chapterLessonClient.getLessonStatement(tokenOf(GUEST), chapter.getJid(), "Y").getNextResourcePath())
                .contains("/problems/A");

        var worksheet = chapterProblemClient.getProblemWorksheet(null, chapter.getJid(), "A");
        assertThat(worksheet.getWorksheet().getStatement().getTitle()).isEqualTo("Add Two Numbers");
        assertThat(worksheet.getWorksheet().getReasonNotAllowedToSubmit()).contains("You must log in to submit.");

        // User A gets the problem wrong. The editorial and the solutions of others stay hidden.

        Submission solutionB = submit(USER_B, chapter.getJid(), "A", "ac.cpp");
        awaitVerdict(solutionB, Verdict.ACCEPTED);
        awaitVerdict(submit(USER_A, chapter.getJid(), "A", "wa-40.cpp"), Verdict.WRONG_ANSWER);

        worksheet = chapterProblemClient.getProblemWorksheet(userAToken, chapter.getJid(), "A");
        assertThat(worksheet.getWorksheet().getReasonNotAllowedToSubmit()).isEmpty();
        assertThat(worksheet.getProgress()).isEqualTo(progress(Verdict.WRONG_ANSWER, 40));
        assertThat(worksheet.getEditorial()).isEmpty();
        assertThat(worksheet.getLastSubmissionSource()).isPresent();

        SubmissionWithSource hiddenSolutionB =
                submissionClient.getSubmissionWithSourceById(userAToken, solutionB.getId()).getData();
        assertThat(hiddenSolutionB.getSource()).isEmpty();
        assertThat(hiddenSolutionB.getReasonNotAllowedToViewSource()).isPresent();

        // Solving the problem reveals both.

        awaitVerdict(submit(USER_A, chapter.getJid(), "A", "ac.cpp"), Verdict.ACCEPTED);

        worksheet = chapterProblemClient.getProblemWorksheet(userAToken, chapter.getJid(), "A");
        assertThat(worksheet.getProgress()).isEqualTo(progress(Verdict.ACCEPTED, 100));
        assertThat(worksheet.getEditorial()).isPresent();
        assertThat(submissionClient.getSubmissionWithSourceById(userAToken, solutionB.getId()).getData().getSource())
                .isPresent();

        // Their progress shows up in the chapter and in the course.

        assertThat(chapterProblemClient.getProblems(userAToken, chapter.getJid()).getProblemProgressesMap())
                .containsEntry(problem1.getJid(), progress(Verdict.ACCEPTED, 100));
        assertThat(courseChapterClient.getChapters(userAToken, course.getJid()).getChapterProgressesMap())
                .containsEntry(
                        chapter.getJid(),
                        new ChapterProgress.Builder().solvedProblems(1).totalProblems(2).build());
        assertThat(courseClient.getCourses(userAToken).getCourseProgressesMap())
                .containsEntry(
                        course.getJid(),
                        new CourseProgress.Builder().solvedProblems(1).totalProblems(2).build());

        // A teacher follows the progress of several users at once.

        var userProgresses = courseChapterClient.getChapterUserProgresses(
                tokenOf(GUEST),
                course.getJid(),
                new CourseChapterUserProgressesData.Builder().addUsernames(USER_A, USER).build());
        assertThat(userProgresses.getTotalProblemsList()).containsExactly(2);
        assertThat(userProgresses.getUserProgressesMap())
                .isEqualTo(Map.of(USER_A, List.of(1), USER, List.of(0)));

        assertNotFound(() -> courseChapterClient.getChapterUserProgresses(
                tokenOf(GUEST),
                course.getJid(),
                new CourseChapterUserProgressesData.Builder().addUsernames(USER_A, "bogus").build()))
                .hasMessageContaining("User 'bogus' not found.");
    }

    @Test
    void solve_problem_set() {
        // The admin prepares a problem set from the problems of a past contest.

        updateProblemStatement(ADMIN, problem2, "Sort Numbers", "text");
        createProblemEditorial(ADMIN, problem2);

        Contest contest = createContest(CONTEST_1_SLUG);
        ProblemSet problemSet = createProblemSet(createArchive("past-contests"), "contest-2020");
        problemSetProblemClient.setProblems(adminToken, problemSet.getJid(), List.of(
                problemSetProblemData("A", PROBLEM_1_SLUG),
                new ProblemSetProblemData.Builder()
                        .from(problemSetProblemData("B", PROBLEM_2_SLUG))
                        .addContestSlugs(CONTEST_1_SLUG)
                        .build()));

        // Users open a problem and submit to it.

        var worksheet = problemSetProblemClient.getProblemWorksheet(userAToken, problemSet.getJid(), "B");
        assertThat(worksheet.getWorksheet().getStatement().getTitle()).isEqualTo("Sort Numbers");
        assertThat(worksheet.getWorksheet().getReasonNotAllowedToSubmit()).isEmpty();

        awaitVerdict(submit(USER_A, problemSet.getJid(), "A", "ac.cpp"), Verdict.ACCEPTED);
        awaitVerdict(submit(USER_A, problemSet.getJid(), "B", "wa-30.cpp"), Verdict.WRONG_ANSWER);
        awaitVerdict(submit(USER_B, problemSet.getJid(), "B", "ac.cpp"), Verdict.ACCEPTED);

        // The report of the problem shows who solved it, and how the user themself did.

        var report = problemSetProblemClient.getProblemReport(userAToken, problemSet.getJid(), "B");
        assertThat(report.getProgress()).isEqualTo(progress(Verdict.WRONG_ANSWER, 30));
        assertThat(report.getDifficulty().getStats()).isEqualTo(new ProblemStats.Builder()
                .totalScores(130)
                .totalUsersAccepted(1)
                .totalUsersTried(2)
                .build());
        assertThat(report.getTopStats().getTopUsersByScore())
                .extracting(ProblemTopStatsEntry::getUserJid, ProblemTopStatsEntry::getStats)
                .containsExactly(tuple(userB.getJid(), 100), tuple(userA.getJid(), 30));
        assertThat(report.getTopStats().getTopUsersByTime())
                .extracting(ProblemTopStatsEntry::getUserJid)
                .containsExactly(userB.getJid());
        assertThat(report.getContests()).extracting(ContestInfo::getSlug).containsExactly(contest.getSlug());
        assertThat(report.getMetadata().hasEditorial()).isTrue();
        assertThat(report.getProfilesMap()).containsKeys(userA.getJid(), userB.getJid());

        assertThat(problemSetProblemClient.getProblemEditorial(userAToken, problemSet.getJid(), "B").getEditorial())
                .isNotNull();

        // The problem set shows the total score of the user. Others can look at each problem's.

        ProblemSetProgress progress = new ProblemSetProgress.Builder().score(130).totalProblems(2).build();
        assertThat(problemSetClient.getProblemSetStats(userAToken, problemSet.getJid()).getProgress())
                .isEqualTo(progress);
        assertThat(problemSetClient.getProblemSets(userAToken, null).getProblemSetProgressesMap())
                .containsEntry(problemSet.getJid(), progress);

        assertThat(problemSetClient.getProblemSetUserProgresses(new ProblemSetUserProgressesData.Builder()
                .addUsernames(USER_A, USER)
                .addProblemSetSlugs("contest-2020")
                .build()).getUserProgressesMap())
                .isEqualTo(Map.of(
                        USER_A, Map.of("contest-2020", Map.of(
                                "A", progress(Verdict.ACCEPTED, 100),
                                "B", progress(Verdict.WRONG_ANSWER, 30))),
                        USER, Map.of("contest-2020", Map.of())));

        assertNotFound(() -> problemSetClient.getProblemSetUserProgresses(new ProblemSetUserProgressesData.Builder()
                .addUsernames(USER_A, "bogus")
                .addProblemSetSlugs("contest-2020")
                .build()))
                .hasMessageContaining("User 'bogus' not found.");
        assertNotFound(() -> problemSetClient.getProblemSetUserProgresses(new ProblemSetUserProgressesData.Builder()
                .addUsernames(USER_A)
                .addProblemSetSlugs("contest-2020", "bogus")
                .build()))
                .hasMessageContaining("Problem set 'bogus' not found.");

        // All of it counts towards their total score.

        assertThat(userStatsClient.getUserStats(USER_A)).isEqualTo(new UserStats.Builder()
                .totalScores(130)
                .totalProblemsTried(2)
                .putTotalProblemVerdictsMap("AC", 1L)
                .putTotalProblemVerdictsMap("WA", 1L)
                .build());
        assertThat(userStatsClient.getTopUserStats(1, 10).getData().getPage())
                .extracting(UserTopStatsEntry::getUserJid, UserTopStatsEntry::getTotalScores)
                .containsExactly(tuple(userA.getJid(), 130), tuple(userB.getJid(), 100));
    }

    private Submission submit(String username, String containerJid, String problemAlias, String filename) {
        return submissionClient.createSubmission(
                tokenOf(username),
                containerJid,
                problemAlias,
                "Cpp11",
                sourceFile(filename));
    }

    private void awaitVerdict(Submission submission, Verdict verdict) {
        await().untilAsserted(() -> assertThat(
                submissionClient.getSubmission(adminToken, submission.getJid()).getLatestGrading().get().getVerdict())
                .isEqualTo(verdict));
    }

    private static ProblemProgress progress(Verdict verdict, int score) {
        return new ProblemProgress.Builder().verdict(verdict.getCode()).score(score).build();
    }

    private static void updateLessonStatement(Lesson lesson, String title, String text) {
        createClient(LessonStatementClient.class).updateStatement(
                adminToken,
                lesson.getJid(),
                "en-US",
                new LessonStatement.Builder().title(title).text(text).build());
        createClient(LessonVersionClient.class).commitVersionLocalChanges(
                adminToken,
                lesson.getJid(),
                new LessonVersionCommitData.Builder().title("Update statement").description("").build());
    }
}

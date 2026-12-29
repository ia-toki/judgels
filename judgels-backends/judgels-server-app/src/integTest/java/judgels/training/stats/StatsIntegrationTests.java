package judgels.training.stats;

import static judgels.api.catalog.problem.ProblemType.BUNDLE;
import static judgels.api.catalog.problem.ProblemType.PROGRAMMING;
import static judgels.grading.api.Verdict.ACCEPTED;
import static judgels.grading.api.Verdict.OK;
import static judgels.grading.api.Verdict.PENDING;
import static judgels.grading.api.Verdict.RUNTIME_ERROR;
import static judgels.grading.api.Verdict.WRONG_ANSWER;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import judgels.api.catalog.problem.ProblemType;
import judgels.api.submission.bundle.ItemSubmission;
import judgels.api.submission.bundle.ItemVerdict;
import judgels.api.submission.programming.Grading;
import judgels.api.submission.programming.Submission;
import judgels.api.training.archive.Archive;
import judgels.api.training.archive.ArchiveCreateData;
import judgels.api.training.chapter.Chapter;
import judgels.api.training.chapter.ChapterCreateData;
import judgels.api.training.chapter.ChapterProgress;
import judgels.api.training.chapter.problem.ChapterProblem;
import judgels.api.training.course.Course;
import judgels.api.training.course.CourseCreateData;
import judgels.api.training.course.CourseProgress;
import judgels.api.training.course.chapter.CourseChapter;
import judgels.api.training.problemset.ProblemSet;
import judgels.api.training.problemset.ProblemSetCreateData;
import judgels.api.training.problemset.ProblemSetProgress;
import judgels.api.training.problemset.problem.ProblemSetProblem;
import judgels.api.training.stats.ProblemProgress;
import judgels.api.training.stats.ProblemStats;
import judgels.api.training.stats.ProblemTopStats;
import judgels.api.training.stats.ProblemTopStatsEntry;
import judgels.api.training.stats.UserStats;
import judgels.api.training.stats.UserTopStatsEntry;
import judgels.grading.api.GradingResultDetails;
import judgels.grading.api.SandboxExecutionResult;
import judgels.grading.api.SandboxExecutionStatus;
import judgels.grading.api.TestCaseResult;
import judgels.grading.api.TestGroupResult;
import judgels.grading.api.Verdict;
import judgels.persistence.WithHibernateSession;
import judgels.persistence.model.ArchiveModel;
import judgels.persistence.model.ChapterModel;
import judgels.persistence.model.ChapterProblemModel;
import judgels.persistence.model.CourseChapterModel;
import judgels.persistence.model.CourseModel;
import judgels.persistence.model.ProblemContestModel;
import judgels.persistence.model.ProblemSetModel;
import judgels.persistence.model.ProblemSetProblemModel;
import judgels.persistence.model.StatsUserModel;
import judgels.persistence.model.StatsUserProblemModel;
import judgels.training.BaseTrainingIntegrationTests;
import judgels.training.TrainingIntegrationTestComponent;
import judgels.training.archive.ArchiveStore;
import judgels.training.chapter.ChapterStore;
import judgels.training.chapter.problem.ChapterProblemStore;
import judgels.training.course.CourseStore;
import judgels.training.course.chapter.CourseChapterStore;
import judgels.training.problemset.ProblemSetStore;
import judgels.training.problemset.problem.ProblemSetProblemStore;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@WithHibernateSession(models = {
        ArchiveModel.class,
        CourseModel.class,
        CourseChapterModel.class,
        ChapterModel.class,
        ChapterProblemModel.class,
        ProblemSetModel.class,
        ProblemSetProblemModel.class,
        ProblemContestModel.class,
        StatsUserModel.class,
        StatsUserProblemModel.class})
class StatsIntegrationTests extends BaseTrainingIntegrationTests {
    private static final String USER_JID_1 = "JIDUSER-1";
    private static final String USER_JID_2 = "JIDUSER-2";
    private static final String PROBLEM_JID_1 = "JIDPROG-1";
    private static final String PROBLEM_JID_2 = "JIDPROG-2";
    private static final String PROBLEM_JID_3 = "JIDPROG-3";
    private static final String PROBLEM_JID_4 = "JIDBUND-4";

    private CourseStore courseStore;
    private CourseChapterStore courseChapterStore;
    private ChapterStore chapterStore;
    private ChapterProblemStore chapterProblemStore;
    private ArchiveStore archiveStore;
    private ProblemSetStore problemSetStore;
    private ProblemSetProblemStore problemSetProblemStore;
    private StatsStore statsStore;

    private SubmissionStatsProcessor programmingStatsProcessor;
    private ItemSubmissionStatsProcessor bundleStatsProcessor;

    @BeforeEach
    void before(SessionFactory sessionFactory) {
        TrainingIntegrationTestComponent component = createComponent(sessionFactory);

        courseStore = component.courseStore();
        courseChapterStore = component.courseChapterStore();
        chapterStore = component.chapterStore();
        chapterProblemStore = component.chapterProblemStore();
        archiveStore = component.archiveStore();
        problemSetStore = component.problemSetStore();
        problemSetProblemStore = component.problemSetProblemStore();
        statsStore = component.statsStore();
        programmingStatsProcessor = component.programmingStatsProcessor();
        bundleStatsProcessor = component.bundleStatsProcessor();
    }

    @Test
    void chapter_flow() {
        Course course = createCourse("course");

        Chapter chapter1 = createChapter("chapter1");
        Chapter chapter2 = createChapter("chapter2");
        Chapter chapter3 = createChapter("chapter3");

        courseChapterStore.setChapters(course.getJid(), List.of(
                courseChapter("01", chapter1),
                courseChapter("02", chapter2),
                courseChapter("03", chapter3)));

        chapterProblemStore.setProblems(chapter1.getJid(), List.of(
                chapterProblem("A", PROGRAMMING, PROBLEM_JID_1)));
        chapterProblemStore.setProblems(chapter2.getJid(), List.of(
                chapterProblem("A", PROGRAMMING, PROBLEM_JID_2),
                chapterProblem("B", PROGRAMMING, PROBLEM_JID_3),
                chapterProblem("C", BUNDLE, PROBLEM_JID_4)));

        submit(USER_JID_1, "randomJid", "randomJid", ACCEPTED, 100, 100, 32000);

        assertCourseProgress(course.getJid(), 0, 4);
        assertChapterProgresses(chapter1.getJid(), 0, 1, chapter2.getJid(), 0, 3);

        submit(USER_JID_1, chapter1.getJid(), PROBLEM_JID_1, WRONG_ANSWER, 20, 100, 32000);

        assertCourseProgress(course.getJid(), 0, 4);
        assertChapterProgresses(chapter1.getJid(), 0, 1, chapter2.getJid(), 0, 3);

        submit(USER_JID_1, chapter1.getJid(), PROBLEM_JID_1, WRONG_ANSWER, 70, 100, 32000);

        assertCourseProgress(course.getJid(), 0, 4);
        assertChapterProgresses(chapter1.getJid(), 0, 1, chapter2.getJid(), 0, 3);

        submit(USER_JID_1, chapter1.getJid(), PROBLEM_JID_1, ACCEPTED, 100, 0, 32000);

        assertCourseProgress(course.getJid(), 1, 4);
        assertChapterProgresses(chapter1.getJid(), 1, 1, chapter2.getJid(), 0, 3);

        submit(USER_JID_1, chapter1.getJid(), PROBLEM_JID_1, WRONG_ANSWER, 50, 100, 32000);

        assertCourseProgress(course.getJid(), 1, 4);
        assertChapterProgresses(chapter1.getJid(), 1, 1, chapter2.getJid(), 0, 3);

        submit(USER_JID_1, chapter2.getJid(), PROBLEM_JID_2, ACCEPTED, 100, 100, 32000);

        assertCourseProgress(course.getJid(), 2, 4);
        assertChapterProgresses(chapter1.getJid(), 1, 1, chapter2.getJid(), 1, 3);

        submit(USER_JID_1, chapter2.getJid(), PROBLEM_JID_3, OK, 100, 100, 32000);

        assertCourseProgress(course.getJid(), 3, 4);
        assertChapterProgresses(chapter1.getJid(), 1, 1, chapter2.getJid(), 2, 3);

        submitItem(USER_JID_1, chapter2.getJid(), PROBLEM_JID_4, ItemVerdict.WRONG_ANSWER);

        assertCourseProgress(course.getJid(), 3, 4);
        assertChapterProgresses(chapter1.getJid(), 1, 1, chapter2.getJid(), 2, 3);

        submitItem(USER_JID_1, chapter2.getJid(), PROBLEM_JID_4, ItemVerdict.ACCEPTED);

        assertCourseProgress(course.getJid(), 4, 4);
        assertChapterProgresses(chapter1.getJid(), 1, 1, chapter2.getJid(), 3, 3);
    }

    @Test
    void course_progresses_of_multiple_courses() {
        Course course1 = createCourse("course1");
        Course course2 = createCourse("course2");
        Course emptyCourse = createCourse("empty-course");

        Chapter chapter1 = createChapter("chapter1");
        Chapter chapter2 = createChapter("chapter2");
        Chapter chapter3 = createChapter("chapter3");

        courseChapterStore.setChapters(course1.getJid(), List.of(
                courseChapter("01", chapter1),
                courseChapter("02", chapter2)));
        courseChapterStore.setChapters(course2.getJid(), List.of(
                courseChapter("01", chapter3)));

        chapterProblemStore.setProblems(chapter1.getJid(), List.of(
                chapterProblem("A", PROGRAMMING, PROBLEM_JID_1)));
        chapterProblemStore.setProblems(chapter2.getJid(), List.of(
                chapterProblem("A", PROGRAMMING, PROBLEM_JID_2),
                chapterProblem("B", BUNDLE, PROBLEM_JID_4)));
        chapterProblemStore.setProblems(chapter3.getJid(), List.of(
                chapterProblem("A", PROGRAMMING, PROBLEM_JID_3)));

        submit(USER_JID_1, chapter1.getJid(), PROBLEM_JID_1, ACCEPTED, 100, 100, 32000);
        submit(USER_JID_1, chapter2.getJid(), PROBLEM_JID_2, ACCEPTED, 100, 100, 32000);
        submit(USER_JID_1, chapter3.getJid(), PROBLEM_JID_3, WRONG_ANSWER, 50, 100, 32000);
        submit(USER_JID_2, chapter3.getJid(), PROBLEM_JID_3, ACCEPTED, 100, 100, 32000);

        assertThat(statsStore.getCourseProgressesMap(
                USER_JID_1, Set.of(course1.getJid(), course2.getJid(), emptyCourse.getJid())))
                .isEqualTo(Map.of(
                        course1.getJid(), courseProgress(2, 3),
                        course2.getJid(), courseProgress(0, 1),
                        emptyCourse.getJid(), courseProgress(0, 0)));
        assertThat(statsStore.getCourseProgressesMap(USER_JID_1, Set.of())).isEmpty();
    }

    @Test
    void problem_set_flow() {
        Archive archive = archiveStore.createArchive(new ArchiveCreateData.Builder()
                .slug("archive")
                .name("Archive")
                .category("Category")
                .build());
        ProblemSet problemSet1 = createProblemSet(archive, "ps1", "Problem Set 1");
        ProblemSet problemSet2 = createProblemSet(archive, "ps2", "Problem Set 2");

        problemSetProblemStore.setProblems(problemSet1.getJid(), List.of(
                problemSetProblem("A", PROBLEM_JID_1),
                problemSetProblem("B", PROBLEM_JID_2)));

        problemSetProblemStore.setProblems(problemSet2.getJid(), List.of(
                problemSetProblem("P-1", PROBLEM_JID_1)));

        submit(USER_JID_1, "randomJid", "randomJid", ACCEPTED, 100, 100, 32000);

        assertProblemProgresses(PENDING, 0, PENDING, 0);
        assertProblemStats(0, 0, 0);
        assertProblemTopStats(List.of(), List.of(), List.of());
        assertProblemSetProgresses(problemSet1.getJid(), 0, 0, 2);
        assertProblemSetProgresses(problemSet2.getJid(), 0, 0, 1);

        // It doesn't matter which problemset we submit for PROBLEM_JID_1 -- both problemset stats will be updated
        submit(USER_JID_1, problemSet1.getJid(), PROBLEM_JID_1, WRONG_ANSWER, 70, 100, 32000);

        assertProblemProgresses(WRONG_ANSWER, 70, PENDING, 0);
        assertProblemStats(70, 0, 1);
        assertProblemTopStats(
                List.of(topStatsEntry(USER_JID_1, 70)),
                List.of(),
                List.of());
        assertProblemSetProgresses(problemSet1.getJid(), 70, 0, 2);
        assertProblemSetProgresses(problemSet2.getJid(), 70, 0, 1);

        // It doesn't matter which problemset we submit for PROBLEM_JID_1 -- both problemset stats will be updated
        submit(USER_JID_1, problemSet2.getJid(), PROBLEM_JID_1, WRONG_ANSWER, 50, 100, 32000);

        assertProblemProgresses(WRONG_ANSWER, 50, PENDING, 0);
        assertProblemStats(50, 0, 1);
        assertProblemTopStats(
                List.of(topStatsEntry(USER_JID_1, 50)),
                List.of(),
                List.of());
        assertProblemSetProgresses(problemSet1.getJid(), 50, 0, 2);
        assertProblemSetProgresses(problemSet2.getJid(), 50, 0, 1);

        submit(USER_JID_2, problemSet1.getJid(), PROBLEM_JID_1, ACCEPTED, 100, 200, 40000);

        assertProblemProgresses(WRONG_ANSWER, 50, ACCEPTED, 100);
        assertProblemStats(150, 1, 2);
        assertProblemTopStats(
                List.of(topStatsEntry(USER_JID_2, 100), topStatsEntry(USER_JID_1, 50)),
                List.of(topStatsEntry(USER_JID_2, 200)),
                List.of(topStatsEntry(USER_JID_2, 40000)));
        assertProblemSetProgresses(problemSet1.getJid(), 50, 100, 2);
        assertProblemSetProgresses(problemSet2.getJid(), 50, 100, 1);

        submit(USER_JID_1, problemSet1.getJid(), PROBLEM_JID_1, OK, 100, 50, 50000);

        assertProblemProgresses(ACCEPTED, 100, ACCEPTED, 100);
        assertProblemStats(200, 2, 2);
        assertProblemTopStats(
                List.of(topStatsEntry(USER_JID_2, 100), topStatsEntry(USER_JID_1, 100)),
                List.of(topStatsEntry(USER_JID_1, 50), topStatsEntry(USER_JID_2, 200)),
                List.of(topStatsEntry(USER_JID_2, 40000), topStatsEntry(USER_JID_1, 50000)));
        assertProblemSetProgresses(problemSet1.getJid(), 100, 100, 2);
        assertProblemSetProgresses(problemSet2.getJid(), 100, 100, 1);

        submit(USER_JID_1, problemSet1.getJid(), PROBLEM_JID_1, ACCEPTED, 100, 300, 30000);

        assertProblemProgresses(ACCEPTED, 100, ACCEPTED, 100);
        assertProblemStats(200, 2, 2);
        assertProblemTopStats(
                List.of(topStatsEntry(USER_JID_2, 100), topStatsEntry(USER_JID_1, 100)),
                List.of(topStatsEntry(USER_JID_2, 200), topStatsEntry(USER_JID_1, 300)),
                List.of(topStatsEntry(USER_JID_1, 30000), topStatsEntry(USER_JID_2, 40000)));
        assertProblemSetProgresses(problemSet1.getJid(), 100, 100, 2);
        assertProblemSetProgresses(problemSet2.getJid(), 100, 100, 1);

        submit(USER_JID_1, problemSet1.getJid(), PROBLEM_JID_1, WRONG_ANSWER, 30, 1000, 60000);

        assertProblemProgresses(ACCEPTED, 100, ACCEPTED, 100);
        assertProblemStats(200, 2, 2);
        assertProblemTopStats(
                List.of(topStatsEntry(USER_JID_2, 100), topStatsEntry(USER_JID_1, 100)),
                List.of(topStatsEntry(USER_JID_2, 200), topStatsEntry(USER_JID_1, 300)),
                List.of(topStatsEntry(USER_JID_1, 30000), topStatsEntry(USER_JID_2, 40000)));
        assertProblemSetProgresses(problemSet1.getJid(), 100, 100, 2);
        assertProblemSetProgresses(problemSet2.getJid(), 100, 100, 1);

        submit(USER_JID_1, problemSet1.getJid(), PROBLEM_JID_1, ACCEPTED, 100, 200, 30000);

        assertProblemProgresses(ACCEPTED, 100, ACCEPTED, 100);
        assertProblemStats(200, 2, 2);
        assertProblemTopStats(
                List.of(topStatsEntry(USER_JID_2, 100), topStatsEntry(USER_JID_1, 100)),
                List.of(topStatsEntry(USER_JID_2, 200), topStatsEntry(USER_JID_1, 200)),
                List.of(topStatsEntry(USER_JID_1, 30000), topStatsEntry(USER_JID_2, 40000)));
        assertProblemSetProgresses(problemSet1.getJid(), 100, 100, 2);
        assertProblemSetProgresses(problemSet2.getJid(), 100, 100, 1);

        submit(USER_JID_1, problemSet1.getJid(), PROBLEM_JID_2, RUNTIME_ERROR, 40, 100, 32000);

        assertProblemSetProgresses(problemSet1.getJid(), 140, 100, 2);
        assertProblemSetProgresses(problemSet2.getJid(), 100, 100, 1);

        assertUserStats(USER_JID_1, 140, 2, Map.of(
                ACCEPTED.getCode(), 1L,
                RUNTIME_ERROR.getCode(), 1L));

        assertUserStats(USER_JID_2, 100, 1, Map.of(
                ACCEPTED.getCode(), 1L));

        assertUserTopStats(USER_JID_1, 140, USER_JID_2, 100);

        submit(USER_JID_2, problemSet1.getJid(), PROBLEM_JID_2, RUNTIME_ERROR, 40, 100, 32000);

        assertUserTopStats(USER_JID_1, 140, USER_JID_2, 140);
    }

    private Course createCourse(String slug) {
        return courseStore.createCourse(new CourseCreateData.Builder().slug(slug).name(slug).build());
    }

    private Chapter createChapter(String slug) {
        return chapterStore.createChapter(new ChapterCreateData.Builder().slug(slug).name(slug).build());
    }

    private ProblemSet createProblemSet(Archive archive, String slug, String name) {
        return problemSetStore.createProblemSet(new ProblemSetCreateData.Builder()
                .slug(slug)
                .name(name)
                .archiveSlug(archive.getSlug())
                .build());
    }

    private static CourseProgress courseProgress(int solvedProblems, int totalProblems) {
        return new CourseProgress.Builder().solvedProblems(solvedProblems).totalProblems(totalProblems).build();
    }

    private static CourseChapter courseChapter(String alias, Chapter chapter) {
        return new CourseChapter.Builder().alias(alias).chapterJid(chapter.getJid()).build();
    }

    private static ChapterProblem chapterProblem(String alias, ProblemType type, String problemJid) {
        return new ChapterProblem.Builder().alias(alias).type(type).problemJid(problemJid).build();
    }

    private static ProblemSetProblem problemSetProblem(String alias, String problemJid) {
        return new ProblemSetProblem.Builder().alias(alias).type(PROGRAMMING).problemJid(problemJid).build();
    }

    private static ProblemTopStatsEntry topStatsEntry(String userJid, int stats) {
        return new ProblemTopStatsEntry.Builder().userJid(userJid).stats(stats).build();
    }

    private void submit(
            String userJid, String containerJid, String problemJid, Verdict verdict, int score, int time, int memory) {

        programmingStatsProcessor.accept(new Submission.Builder()
                .id(1)
                .jid("JIDSUBM")
                .userJid(userJid)
                .containerJid(containerJid)
                .problemJid(problemJid)
                .gradingEngine("Batch")
                .gradingLanguage("Cpp")
                .time(Instant.now())
                .latestGrading(new Grading.Builder()
                        .id(1)
                        .jid("JIDGRAD")
                        .verdict(verdict)
                        .score(score)
                        .details(new GradingResultDetails.Builder()
                                .addTestDataResults(new TestGroupResult.Builder()
                                        .id(1)
                                        .addTestCaseResults(new TestCaseResult.Builder()
                                                .verdict(verdict)
                                                .score("" + score)
                                                .executionResult(new SandboxExecutionResult.Builder()
                                                        .status(SandboxExecutionStatus.ZERO_EXIT_CODE)
                                                        .time(time)
                                                        .memory(memory)
                                                        .build())
                                                .build())
                                        .build())
                                .build())
                        .build())
                .build());
    }

    private void submitItem(String userJid, String containerJid, String problemJid, ItemVerdict verdict) {
        judgels.api.submission.bundle.Grading grading = new judgels.api.submission.bundle.Grading.Builder()
                .verdict(verdict)
                .build();
        bundleStatsProcessor.accept(new ItemSubmission.Builder()
                .jid("JIDSUBB")
                .userJid(userJid)
                .containerJid(containerJid)
                .problemJid(problemJid)
                .itemJid("itemJid")
                .answer("a")
                .time(Instant.now())
                .grading(grading)
                .build(), Map.of("itemJid", Optional.of(grading)));
    }

    private void assertCourseProgress(String courseJid, int solvedProblems, int totalProblems) {
        assertThat(statsStore.getCourseProgressesMap(USER_JID_1, Set.of(courseJid)))
                .isEqualTo(Map.of(courseJid, courseProgress(solvedProblems, totalProblems)));
    }

    private void assertChapterProgresses(
            String chapterJid1, int solved1, int total1,
            String chapterJid2, int solved2, int total2) {

        assertThat(statsStore.getChapterProgressesMap(USER_JID_1, Set.of(chapterJid1, chapterJid2)))
                .isEqualTo(Map.of(
                        chapterJid1, new ChapterProgress.Builder()
                                .solvedProblems(solved1)
                                .totalProblems(total1)
                                .build(),
                        chapterJid2, new ChapterProgress.Builder()
                                .solvedProblems(solved2)
                                .totalProblems(total2)
                                .build()));
    }

    private void assertProblemProgresses(Verdict verdict1, int score1, Verdict verdict2, int score2) {
        assertThat(statsStore.getProblemProgressesMap(USER_JID_1, Set.of(PROBLEM_JID_1)).get(PROBLEM_JID_1))
                .isEqualTo(new ProblemProgress.Builder()
                        .verdict(verdict1.getCode())
                        .score(score1)
                        .build());
        assertThat(statsStore.getProblemProgressesMap(USER_JID_2, Set.of(PROBLEM_JID_1)).get(PROBLEM_JID_1))
                .isEqualTo(new ProblemProgress.Builder()
                        .verdict(verdict2.getCode())
                        .score(score2)
                        .build());
    }

    private void assertProblemStats(int total, int accepted, int tried) {
        assertThat(statsStore.getProblemStatsMap(Set.of(PROBLEM_JID_1)).get(PROBLEM_JID_1))
                .isEqualTo(new ProblemStats.Builder()
                        .totalScores(total)
                        .totalUsersAccepted(accepted)
                        .totalUsersTried(tried)
                        .build());
    }

    private void assertProblemTopStats(
            List<ProblemTopStatsEntry> topScore,
            List<ProblemTopStatsEntry> topTime,
            List<ProblemTopStatsEntry> topMemory) {

        assertThat(statsStore.getProblemTopStats(PROBLEM_JID_1))
                .isEqualTo(new ProblemTopStats.Builder()
                        .topUsersByScore(topScore)
                        .topUsersByTime(topTime)
                        .topUsersByMemory(topMemory)
                        .build());
    }

    private void assertProblemSetProgresses(String problemSetJid, int score1, int score2, int total) {
        assertThat(statsStore.getProblemSetProgressesMap(USER_JID_1, Set.of(problemSetJid)).get(problemSetJid))
                .isEqualTo(new ProblemSetProgress.Builder()
                        .score(score1)
                        .totalProblems(total)
                        .build());
        assertThat(statsStore.getProblemSetProgressesMap(USER_JID_2, Set.of(problemSetJid)).get(problemSetJid))
                .isEqualTo(new ProblemSetProgress.Builder()
                        .score(score2)
                        .totalProblems(total)
                        .build());
    }

    private void assertUserStats(String userJid, int total, int tried, Map<String, Long> verdicts) {
        assertThat(statsStore.getUserStats(userJid))
                .isEqualTo(new UserStats.Builder()
                        .totalScores(total)
                        .totalProblemsTried(tried)
                        .totalProblemVerdictsMap(verdicts)
                        .build());
    }

    private void assertUserTopStats(String userJid1, int total1, String userJid2, int total2) {
        assertThat(statsStore.getTopUserStats(1, 20).getPage())
                .containsExactly(
                        new UserTopStatsEntry.Builder().userJid(userJid1).totalScores(total1).build(),
                        new UserTopStatsEntry.Builder().userJid(userJid2).totalScores(total2).build());
    }
}

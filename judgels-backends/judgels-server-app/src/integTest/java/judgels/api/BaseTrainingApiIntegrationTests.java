package judgels.api;

import static judgels.api.catalog.problem.ProblemType.PROGRAMMING;

import java.util.List;
import judgels.BaseJudgelsApiIntegrationTests;
import judgels.api.catalog.lesson.Lesson;
import judgels.api.catalog.problem.Problem;
import judgels.api.contest.Contest;
import judgels.api.contest.ContestCreateData;
import judgels.api.training.archive.Archive;
import judgels.api.training.archive.ArchiveCreateData;
import judgels.api.training.chapter.Chapter;
import judgels.api.training.chapter.ChapterCreateData;
import judgels.api.training.chapter.lesson.ChapterLessonData;
import judgels.api.training.chapter.problem.ChapterProblemData;
import judgels.api.training.course.Course;
import judgels.api.training.course.CourseCreateData;
import judgels.api.training.course.chapter.CourseChapterData;
import judgels.api.training.problemset.ProblemSet;
import judgels.api.training.problemset.ProblemSetCreateData;
import judgels.api.training.problemset.problem.ProblemSetProblemData;
import judgels.api.user.User;
import judgels.client.ArchiveClient;
import judgels.client.ChapterClient;
import judgels.client.ChapterLessonClient;
import judgels.client.ChapterProblemClient;
import judgels.client.ContestClient;
import judgels.client.CourseChapterClient;
import judgels.client.CourseClient;
import judgels.client.ProblemSetClient;
import judgels.client.ProblemSetProblemClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;

public abstract class BaseTrainingApiIntegrationTests extends BaseJudgelsApiIntegrationTests {
    protected static final String USER_A = "userA";
    protected static final String USER_B = "userB";

    protected static final String PROBLEM_1_SLUG = "problem-1";
    protected static final String PROBLEM_2_SLUG = "problem-2";
    protected static final String PROBLEM_3_SLUG = "problem-3";

    protected static final String LESSON_1_SLUG = "lesson-1";
    protected static final String LESSON_2_SLUG = "lesson-2";
    protected static final String LESSON_3_SLUG = "lesson-3";

    protected static final String CONTEST_1_SLUG = "contest-1";
    protected static final String CONTEST_2_SLUG = "contest-2";

    protected static User userA;
    protected static User userB;

    protected static String userAToken;
    protected static String userBToken;

    protected static Problem problem1;
    protected static Problem problem2;
    protected static Problem problem3;

    protected static Lesson lesson1;
    protected static Lesson lesson2;
    protected static Lesson lesson3;

    protected CourseClient courseClient = createClient(CourseClient.class);
    protected ChapterClient chapterClient = createClient(ChapterClient.class);
    protected CourseChapterClient courseChapterClient = createClient(CourseChapterClient.class);
    protected ChapterProblemClient chapterProblemClient = createClient(ChapterProblemClient.class);
    protected ChapterLessonClient chapterLessonClient = createClient(ChapterLessonClient.class);
    protected ArchiveClient archiveClient = createClient(ArchiveClient.class);
    protected ProblemSetClient problemSetClient = createClient(ProblemSetClient.class);
    protected ProblemSetProblemClient problemSetProblemClient = createClient(ProblemSetProblemClient.class);

    @BeforeAll
    static void setUpTraining() {
        userA = createUser("userA");
        userAToken = getToken(userA);

        userB = createUser("userB");
        userBToken = getToken(userB);

        problem1 = createProblem(ADMIN, PROBLEM_1_SLUG);
        problem2 = createProblem(ADMIN, PROBLEM_2_SLUG);
        problem3 = createBundleProblem(ADMIN, PROBLEM_3_SLUG);

        lesson1 = createLesson(ADMIN, LESSON_1_SLUG);
        lesson2 = createLesson(ADMIN, LESSON_2_SLUG);
        lesson3 = createLesson(ADMIN, LESSON_3_SLUG);
    }

    @AfterEach
    void deleteTraining() {
        for (String table : List.of(
                "jerahmeel_archive",
                "jerahmeel_problem_set",
                "jerahmeel_problem_set_problem",
                "jerahmeel_problem_contest",
                "jerahmeel_course",
                "jerahmeel_course_chapter",
                "jerahmeel_chapter",
                "jerahmeel_chapter_lesson",
                "jerahmeel_chapter_problem",
                "jerahmeel_programming_submission",
                "jerahmeel_programming_grading",
                "jerahmeel_bundle_item_submission",
                "jerahmeel_stats_user",
                "jerahmeel_stats_user_problem",
                "uriel_contest")) {
            executeSql("DELETE FROM " + table);
        }
    }

    // In these, the name is the same as the slug.

    protected Archive createArchive(String slug) {
        return archiveClient.createArchive(adminToken, new ArchiveCreateData.Builder()
                .slug(slug)
                .name(slug)
                .category("Category")
                .build());
    }

    protected ProblemSet createProblemSet(Archive archive, String slug) {
        return problemSetClient.createProblemSet(adminToken, new ProblemSetCreateData.Builder()
                .slug(slug)
                .name(slug)
                .archiveSlug(archive.getSlug())
                .build());
    }

    protected Course createCourse(String slug) {
        return courseClient.createCourse(adminToken, new CourseCreateData.Builder().slug(slug).name(slug).build());
    }

    protected Chapter createChapter(String slug) {
        return chapterClient.createChapter(adminToken, new ChapterCreateData.Builder().slug(slug).name(slug).build());
    }

    protected static CourseChapterData courseChapterData(String alias, String slug) {
        return new CourseChapterData.Builder().alias(alias).slug(slug).build();
    }

    protected static ProblemSetProblemData problemSetProblemData(String alias, String slug) {
        return new ProblemSetProblemData.Builder().alias(alias).slug(slug).type(PROGRAMMING).build();
    }

    protected static ChapterProblemData chapterProblemData(String alias, String slug) {
        return new ChapterProblemData.Builder().alias(alias).slug(slug).type(PROGRAMMING).build();
    }

    protected static ChapterLessonData chapterLessonData(String alias, String slug) {
        return new ChapterLessonData.Builder().alias(alias).slug(slug).build();
    }

    protected static Contest createContest(String slug) {
        return createClient(ContestClient.class).createContest(adminToken, new ContestCreateData.Builder()
                .slug(slug)
                .build());
    }
}

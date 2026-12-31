package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import judgels.api.training.chapter.Chapter;
import judgels.api.training.course.Course;
import judgels.api.training.course.CourseErrors;
import judgels.api.training.course.chapter.CourseChapter;
import judgels.api.training.course.chapter.CourseChapterUserProgressesData;
import org.junit.jupiter.api.Test;

/** The progress of users in the chapters is covered in {@link TrainingFlowIntegrationTests}. */
class CourseChapterApiIntegrationTests extends BaseTrainingApiIntegrationTests {
    @Test
    void set_get_chapters() {
        Course course = createCourse("course");
        Chapter chapterA = createChapter("chapter-a");
        Chapter chapterB = createChapter("chapter-b");
        chapterLessonClient.setLessons(adminToken, chapterA.getJid(), List.of(
                chapterLessonData("X", LESSON_1_SLUG),
                chapterLessonData("Y", LESSON_2_SLUG)));

        CourseChapter courseChapterA = new CourseChapter.Builder().alias("A").chapterJid(chapterA.getJid()).build();
        CourseChapter courseChapterB = new CourseChapter.Builder().alias("B").chapterJid(chapterB.getJid()).build();
        courseChapterClient.setChapters(adminToken, course.getJid(), List.of(
                courseChapterData("A", "chapter-a"),
                courseChapterData("B", "chapter-b")));
        assertThat(getChapters(course)).containsExactly(courseChapterA, courseChapterB);

        var chapter = courseChapterClient.getChapter(tokenOf(GUEST), course.getJid(), "A");
        assertThat(chapter.getJid()).isEqualTo(chapterA.getJid());
        assertThat(chapter.getName()).isEqualTo("chapter-a");
        assertThat(chapter.getLessonAliases()).containsExactly("X", "Y");

        courseChapterClient.setChapters(adminToken, course.getJid(), List.of(
                courseChapterData("B", "chapter-b")));
        assertThat(getChapters(course)).containsExactly(courseChapterB);

        assertThat(getChapters(createCourse("another-course"))).isEmpty();
    }

    @Test
    void set_chapters__chapter_in_another_course() {
        Course courseA = createCourse("course-a");
        Course courseB = createCourse("course-b");
        Chapter chapter = createChapter("chapter");

        courseChapterClient.setChapters(adminToken, courseA.getJid(), List.of(courseChapterData("A", "chapter")));
        courseChapterClient.setChapters(adminToken, courseB.getJid(), List.of(courseChapterData("B", "chapter")));

        assertThat(getChapters(courseA)).containsExactly(
                new CourseChapter.Builder().alias("A").chapterJid(chapter.getJid()).build());
        assertThat(getChapters(courseB)).containsExactly(
                new CourseChapter.Builder().alias("B").chapterJid(chapter.getJid()).build());
    }

    @Test
    void set_chapters__bad_request() {
        Course course = createCourse("course");
        createChapter("chapter-a");
        createChapter("chapter-b");
        courseChapterClient.setChapters(adminToken, course.getJid(), List.of(courseChapterData("A", "chapter-a")));
        List<CourseChapter> chapters = getChapters(course);

        assertBadRequest(() -> courseChapterClient.setChapters(adminToken, course.getJid(), List.of(
                courseChapterData("A", "chapter-b"),
                courseChapterData("B", "bogus-2"),
                courseChapterData("C", "bogus-1"))))
                .hasFieldOrPropertyWithValue("type", CourseErrors.CHAPTER_SLUGS_NOT_FOUND)
                .hasMessageContaining("bogus-1, bogus-2");
        assertBadRequest(() -> courseChapterClient.setChapters(
                adminToken, course.getJid(), List.of(courseChapterData("", "chapter-a"))))
                .hasMessageContaining("Invalid alias: ''");
        assertThat(getChapters(course)).isEqualTo(chapters);
    }

    @Test
    void get_chapter__not_found() {
        Course course = createCourse("course");
        createChapter("chapter");
        courseChapterClient.setChapters(adminToken, course.getJid(), List.of(courseChapterData("A", "chapter")));

        assertNotFound(() -> courseChapterClient.getChapter(tokenOf(GUEST), course.getJid(), "C"))
                .hasMessageContaining("Chapter 'C' not found.");
    }

    @Test
    void set_get_chapters__access() {
        Course course = createCourse("course");

        assertAccess(token -> courseChapterClient.setChapters(token, course.getJid(), List.of()))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);

        // Guests may get these, but an invalid token is still rejected.
        createChapter("chapter");
        courseChapterClient.setChapters(adminToken, course.getJid(), List.of(courseChapterData("A", "chapter")));
        var data = new CourseChapterUserProgressesData.Builder().addUsernames(USER).build();
        assertAccess(
                token -> courseChapterClient.getChapter(token, course.getJid(), "A"),
                token -> courseChapterClient.getChapterUserProgresses(token, course.getJid(), data))
                .permitted(ADMIN, USER, GUEST);
        assertUnauthorized(() -> courseChapterClient.getChapter("bogus", course.getJid(), "A"));
        assertUnauthorized(() -> courseChapterClient.getChapterUserProgresses("bogus", course.getJid(), data));
    }

    private List<CourseChapter> getChapters(Course course) {
        return courseChapterClient.getChapters(userToken, course.getJid()).getData();
    }
}

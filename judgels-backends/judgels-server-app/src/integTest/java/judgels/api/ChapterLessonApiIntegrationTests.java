package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import judgels.api.training.chapter.Chapter;
import judgels.api.training.chapter.lesson.ChapterLesson;
import judgels.training.chapter.ChapterErrors;
import org.junit.jupiter.api.Test;

/** Reading the lessons is covered in {@link TrainingFlowIntegrationTests}. */
class ChapterLessonApiIntegrationTests extends BaseTrainingApiIntegrationTests {
    @Test
    void set_get_lessons() {
        Chapter chapter = createChapter("chapter");
        assertThat(getLessons(chapter)).isEmpty();

        chapterLessonClient.setLessons(adminToken, chapter.getJid(), List.of(
                chapterLessonData("A", LESSON_1_SLUG),
                chapterLessonData("B", LESSON_2_SLUG)));
        assertThat(getLessons(chapter)).containsExactly(
                new ChapterLesson.Builder().alias("A").lessonJid(lesson1.getJid()).build(),
                new ChapterLesson.Builder().alias("B").lessonJid(lesson2.getJid()).build());

        chapterLessonClient.setLessons(adminToken, chapter.getJid(), List.of(
                chapterLessonData("A", LESSON_3_SLUG)));
        assertThat(getLessons(chapter)).containsExactly(
                new ChapterLesson.Builder().alias("A").lessonJid(lesson3.getJid()).build());

        assertThat(getLessons(createChapter("another-chapter"))).isEmpty();
    }

    @Test
    void set_lessons__lesson_in_another_chapter() {
        Chapter chapterA = createChapter("chapter-a");
        Chapter chapterB = createChapter("chapter-b");

        chapterLessonClient.setLessons(adminToken, chapterA.getJid(), List.of(chapterLessonData("A", LESSON_1_SLUG)));
        chapterLessonClient.setLessons(adminToken, chapterB.getJid(), List.of(chapterLessonData("B", LESSON_1_SLUG)));

        assertThat(getLessons(chapterA)).containsExactly(
                new ChapterLesson.Builder().alias("A").lessonJid(lesson1.getJid()).build());
        assertThat(getLessons(chapterB)).containsExactly(
                new ChapterLesson.Builder().alias("B").lessonJid(lesson1.getJid()).build());
    }

    @Test
    void set_lessons__bad_request() {
        Chapter chapter = createChapter("chapter");
        chapterLessonClient.setLessons(adminToken, chapter.getJid(), List.of(chapterLessonData("A", LESSON_1_SLUG)));
        List<ChapterLesson> lessons = getLessons(chapter);

        assertBadRequest(() -> chapterLessonClient.setLessons(adminToken, chapter.getJid(), List.of(
                chapterLessonData("A", LESSON_2_SLUG),
                chapterLessonData("B", "bogus-2"),
                chapterLessonData("C", "bogus-1"))))
                .hasFieldOrPropertyWithValue("type", ChapterErrors.LESSON_SLUGS_NOT_ALLOWED)
                .hasMessageContaining("bogus-1, bogus-2");
        assertBadRequest(() -> chapterLessonClient.setLessons(
                adminToken, chapter.getJid(), List.of(chapterLessonData("", LESSON_1_SLUG))))
                .hasMessageContaining("Invalid alias: ''");
        assertThat(getLessons(chapter)).isEqualTo(lessons);
    }

    @Test
    void set_lessons__access() {
        Chapter chapter = createChapter("chapter");

        assertAccess(token -> chapterLessonClient.setLessons(token, chapter.getJid(), List.of()))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);
    }

    private List<ChapterLesson> getLessons(Chapter chapter) {
        return chapterLessonClient.getLessons(userToken, chapter.getJid()).getData();
    }
}

package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import judgels.api.training.chapter.Chapter;
import judgels.api.training.chapter.lesson.ChapterLesson;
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
    void access() {
        Chapter chapter = createChapter("chapter");

        assertAccess(token -> chapterLessonClient.setLessons(token, chapter.getJid(), List.of()))
                .forbidden(USER)
                .permitted(ADMIN);
    }

    private List<ChapterLesson> getLessons(Chapter chapter) {
        return chapterLessonClient.getLessons(userToken, chapter.getJid()).getData();
    }
}

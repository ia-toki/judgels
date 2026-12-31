package judgels.api;

import static judgels.training.chapter.ChapterErrors.SLUG_ALREADY_EXISTS;
import static org.assertj.core.api.Assertions.assertThat;

import judgels.api.training.chapter.Chapter;
import judgels.api.training.chapter.ChapterCreateData;
import judgels.api.training.chapter.ChapterUpdateData;
import org.junit.jupiter.api.Test;

class ChapterApiIntegrationTests extends BaseTrainingApiIntegrationTests {
    @Test
    void create_update_get_chapter() {
        Chapter chapter = chapterClient.createChapter(adminToken, new ChapterCreateData.Builder()
                .slug("chapter-a")
                .name("Chapter A")
                .build());
        assertThat(chapter.getSlug()).isEqualTo("chapter-a");
        assertThat(chapter.getName()).isEqualTo("Chapter A");

        Chapter chapterB = createChapter("chapter-b");
        assertThat(chapterClient.getChapters(adminToken).getData()).containsExactly(chapterB, chapter);

        chapter = chapterClient.updateChapter(adminToken, chapter.getJid(), new ChapterUpdateData.Builder()
                .slug("chapter-new")
                .name("New Chapter")
                .build());
        assertThat(chapter.getSlug()).isEqualTo("chapter-new");
        assertThat(chapter.getName()).isEqualTo("New Chapter");
        assertThat(chapterClient.getChapters(adminToken).getData()).containsExactly(chapterB, chapter);
        assertThat(chapterClient.getChapterBySlug(adminToken, "chapter-new")).isEqualTo(chapter);
        assertNotFound(() -> chapterClient.getChapterBySlug(adminToken, "chapter-a"))
                .hasMessageContaining("Chapter 'chapter-a' not found.");
    }

    @Test
    void create_update_chapter__bad_request() {
        Chapter chapterA = createChapter("chapter-a");
        Chapter chapterB = createChapter("chapter-b");

        assertBadRequest(() -> createChapter("chapter-a"))
                .hasFieldOrPropertyWithValue("type", SLUG_ALREADY_EXISTS)
                .hasMessageContaining("Chapter slug 'chapter-a' already exists.");
        assertBadRequest(() -> chapterClient.updateChapter(
                adminToken,
                chapterB.getJid(),
                new ChapterUpdateData.Builder().slug("chapter-a").build()))
                .hasFieldOrPropertyWithValue("type", SLUG_ALREADY_EXISTS)
                .hasMessageContaining("Chapter slug 'chapter-a' already exists.");

        assertThat(chapterClient.getChapters(adminToken).getData()).containsExactlyInAnyOrder(chapterA, chapterB);
    }

    @Test
    void create_update_get_chapter__access() {
        Chapter chapter = createChapter("chapter");

        assertAccess(
                token -> chapterClient.createChapter(token, new ChapterCreateData.Builder()
                        .slug(randomString())
                        .name("Chapter")
                        .build()),
                token -> chapterClient.updateChapter(token, chapter.getJid(), new ChapterUpdateData.Builder().build()),
                token -> chapterClient.getChapters(token),
                token -> chapterClient.getChapterBySlug(token, "chapter"))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);
    }
}

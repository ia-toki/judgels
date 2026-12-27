package judgels.api;

import static judgels.training.chapter.ChapterErrors.SLUG_ALREADY_EXISTS;
import static org.assertj.core.api.Assertions.assertThat;

import judgels.api.training.chapter.Chapter;
import judgels.api.training.chapter.ChapterCreateData;
import judgels.api.training.chapter.ChapterUpdateData;
import org.junit.jupiter.api.Test;

class ChapterApiIntegrationTests extends BaseTrainingApiIntegrationTests {
    @Test
    void end_to_end_flow() {
        // as admin

        Chapter chapterA = chapterClient.createChapter(adminToken, new ChapterCreateData.Builder()
                .slug("chapter-a")
                .name("Chapter A")
                .build());
        assertThat(chapterA.getSlug()).isEqualTo("chapter-a");
        assertThat(chapterA.getName()).isEqualTo("Chapter A");

        chapterA = chapterClient.updateChapter(adminToken, chapterA.getJid(), new ChapterUpdateData.Builder()
                .slug("really-chapter-a")
                .name("Really Chapter A")
                .build());

        assertThat(chapterA.getSlug()).isEqualTo("really-chapter-a");
        assertThat(chapterA.getName()).isEqualTo("Really Chapter A");

        Chapter chapterB = chapterClient.createChapter(adminToken, new ChapterCreateData.Builder()
                .slug("chapter-b")
                .name("Chapter B")
                .build());

        assertThat(chapterB.getName()).isEqualTo("Chapter B");

        assertBadRequest(() -> chapterClient
                .createChapter(adminToken, new ChapterCreateData.Builder().slug("chapter-b").name("Chapter").build()))
                .hasMessageContaining(SLUG_ALREADY_EXISTS);

        String chapterAJid = chapterA.getJid();
        assertBadRequest(() -> chapterClient
                .updateChapter(adminToken, chapterAJid, new ChapterUpdateData.Builder().slug("chapter-b").build()))
                .hasMessageContaining(SLUG_ALREADY_EXISTS);

        var response = chapterClient.getChapters(adminToken);
        assertThat(response.getData()).containsExactly(chapterB, chapterA);

        // as user

        assertForbidden(() -> chapterClient
                .createChapter(userToken, new ChapterCreateData.Builder().slug("chapter-c").name("Chapter C").build()));

        assertForbidden(() -> chapterClient
                .getChapters(userToken));
    }
}

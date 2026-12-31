package judgels.api;

import static judgels.api.training.archive.ArchiveErrors.SLUG_ALREADY_EXISTS;
import static org.assertj.core.api.Assertions.assertThat;

import judgels.api.training.archive.Archive;
import judgels.api.training.archive.ArchiveCreateData;
import judgels.api.training.archive.ArchiveUpdateData;
import org.junit.jupiter.api.Test;

class ArchiveApiIntegrationTests extends BaseTrainingApiIntegrationTests {
    @Test
    void create_update_get_archive() {
        Archive archive = archiveClient.createArchive(adminToken, new ArchiveCreateData.Builder()
                .slug("archive-a")
                .name("Archive A")
                .category("Category")
                .description("This is archive A")
                .build());
        assertThat(archive.getSlug()).isEqualTo("archive-a");
        assertThat(archive.getName()).isEqualTo("Archive A");
        assertThat(archive.getCategory()).isEqualTo("Category");
        assertThat(archive.getDescription()).isEqualTo("This is archive A");

        Archive archiveB = createArchive("archive-b");
        assertThat(archiveClient.getArchives(userToken).getData()).containsExactly(archive, archiveB);

        archive = archiveClient.updateArchive(adminToken, archive.getJid(), new ArchiveUpdateData.Builder()
                .slug("archive-new")
                .name("New Archive")
                .category("New Category")
                .description("This is a new archive")
                .build());
        assertThat(archive.getSlug()).isEqualTo("archive-new");
        assertThat(archive.getName()).isEqualTo("New Archive");
        assertThat(archive.getCategory()).isEqualTo("New Category");
        assertThat(archive.getDescription()).isEqualTo("This is a new archive");
        assertThat(archiveClient.getArchives(userToken).getData()).containsExactly(archiveB, archive);
        assertThat(archiveClient.getArchiveBySlug(tokenOf(GUEST), "archive-new")).isEqualTo(archive);
        assertNotFound(() -> archiveClient.getArchiveBySlug(tokenOf(GUEST), "archive-a"))
                .hasMessageContaining("Archive 'archive-a' not found.");
    }

    @Test
    void create_update_archive__bad_request() {
        Archive archiveA = createArchive("archive-a");
        Archive archiveB = createArchive("archive-b");

        assertBadRequest(() -> createArchive("archive-a"))
                .hasFieldOrPropertyWithValue("type", SLUG_ALREADY_EXISTS)
                .hasMessageContaining("Archive slug 'archive-a' already exists.");
        assertBadRequest(() -> archiveClient.updateArchive(
                adminToken,
                archiveB.getJid(),
                new ArchiveUpdateData.Builder().slug("archive-a").build()))
                .hasFieldOrPropertyWithValue("type", SLUG_ALREADY_EXISTS)
                .hasMessageContaining("Archive slug 'archive-a' already exists.");

        assertThat(archiveClient.getArchives(userToken).getData()).containsExactlyInAnyOrder(archiveA, archiveB);
    }

    @Test
    void create_update_archive__access() {
        Archive archive = createArchive("archive");

        assertAccess(
                token -> archiveClient.createArchive(token, new ArchiveCreateData.Builder()
                        .slug(randomString())
                        .name("Archive")
                        .category("Category")
                        .build()),
                token -> archiveClient.updateArchive(token, archive.getJid(), new ArchiveUpdateData.Builder().build()))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);
    }
}

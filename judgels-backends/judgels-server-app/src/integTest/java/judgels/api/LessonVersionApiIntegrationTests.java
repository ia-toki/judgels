package judgels.api;

import static judgels.api.catalog.lesson.LessonErrors.VERSION_LOCAL_CHANGES_CONFLICT;
import static judgels.api.catalog.lesson.LessonErrors.VERSION_LOCAL_CHANGES_OUTDATED;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import judgels.api.catalog.CatalogVersion;
import judgels.api.catalog.lesson.LessonStatement;
import judgels.api.catalog.lesson.version.LessonVersionCommitData;
import judgels.client.LessonStatementClient;
import judgels.client.LessonVersionClient;
import org.junit.jupiter.api.Test;

class LessonVersionApiIntegrationTests extends BaseCatalogApiIntegrationTests {
    private final LessonStatementClient statementClient = createClient(LessonStatementClient.class);
    private final LessonVersionClient versionClient = createClient(LessonVersionClient.class);

    @Test
    void commit_discard_local_changes() {
        String lessonJid = createLesson(ADMIN, "lesson").getJid();

        var response = versionClient.getVersions(adminToken, lessonJid);
        assertThat(response.getData()).extracting(CatalogVersion::getTitle).containsExactly("Initial commit");
        assertThat(response.getData().get(0).getUserJid()).isEqualTo(admin.getJid());
        assertThat(response.getData().get(0).getDescription()).isEmpty();
        assertThat(response.getProfilesMap()).containsOnlyKeys(admin.getJid());

        // There is nothing to discard yet, and asking must not start any local changes.
        assertPermitted(() -> versionClient.discardVersionLocalChanges(adminToken, lessonJid));
        assertThat(versionClient.hasVersionLocalChanges(adminToken, lessonJid)).isFalse();

        LessonStatement committedStatement = statementClient.getStatement(adminToken, lessonJid, "en-US");

        statementClient.updateStatement(adminToken, lessonJid, "en-US", statement("Discarded"));
        versionClient.discardVersionLocalChanges(adminToken, lessonJid);

        assertThat(versionClient.hasVersionLocalChanges(adminToken, lessonJid)).isFalse();
        assertThat(statementClient.getStatement(adminToken, lessonJid, "en-US")).isEqualTo(committedStatement);

        statementClient.updateStatement(adminToken, lessonJid, "en-US", statement("Committed"));

        // Another editor keeps seeing the committed version until the changes are committed.
        assertThat(statementClient.getStatement(superadminToken, lessonJid, "en-US")).isEqualTo(committedStatement);

        versionClient.commitVersionLocalChanges(adminToken, lessonJid, new LessonVersionCommitData.Builder()
                .title("Update statement")
                .description("Reworded the statement.")
                .build());

        assertThat(versionClient.hasVersionLocalChanges(adminToken, lessonJid)).isFalse();
        assertThat(statementClient.getStatement(superadminToken, lessonJid, "en-US")).isEqualTo(statement("Committed"));

        List<CatalogVersion> versions = versionClient.getVersions(adminToken, lessonJid).getData();
        assertThat(versions).extracting(CatalogVersion::getTitle).containsExactly("Update statement", "Initial commit");
        assertThat(versions.get(0).getDescription()).isEqualTo("Reworded the statement.");
        assertThat(versions.get(0).getUserJid()).isEqualTo(admin.getJid());
    }

    @Test
    void rebase_local_changes() {
        String lessonJid = createLesson(ADMIN, "lesson").getJid();

        // The admin adds a language while the superadmin commits a new statement: the two do not conflict.
        statementClient.addStatementLanguage(adminToken, lessonJid, "id-ID");

        statementClient.updateStatement(superadminToken, lessonJid, "en-US", statement("By superadmin"));
        versionClient.commitVersionLocalChanges(superadminToken, lessonJid, commitData("Update statement"));

        versionClient.rebaseVersionLocalChanges(adminToken, lessonJid);

        assertThat(versionClient.hasVersionLocalChanges(adminToken, lessonJid)).isTrue();
        assertThat(statementClient.getStatement(adminToken, lessonJid, "en-US")).isEqualTo(statement("By superadmin"));

        versionClient.commitVersionLocalChanges(adminToken, lessonJid, commitData("Add language"));

        assertThat(versionClient.getVersions(adminToken, lessonJid).getData())
                .extracting(CatalogVersion::getTitle)
                .containsExactly("Add language", "Update statement", "Initial commit");
        assertThat(statementClient.getStatementLanguages(superadminToken, lessonJid).getEnabledLanguages())
                .containsExactlyInAnyOrder("en-US", "id-ID");
    }

    @Test
    void commit_rebase_local_changes__bad_request() {
        String lessonJid = createLesson(ADMIN, "lesson").getJid();

        assertBadRequest(() -> versionClient.commitVersionLocalChanges(adminToken, lessonJid, commitData("Empty")))
                .hasMessageContaining("There are no local changes.");
        assertBadRequest(() -> versionClient.rebaseVersionLocalChanges(adminToken, lessonJid))
                .hasMessageContaining("There are no local changes.");
        assertThat(versionClient.hasVersionLocalChanges(adminToken, lessonJid)).isFalse();

        // Both write the same statement, so the admin's changes cannot be rebased.
        statementClient.updateStatement(adminToken, lessonJid, "en-US", statement("By admin"));

        statementClient.updateStatement(superadminToken, lessonJid, "en-US", statement("By superadmin"));
        versionClient.commitVersionLocalChanges(superadminToken, lessonJid, commitData("Update statement"));

        assertBadRequest(() -> versionClient
                .commitVersionLocalChanges(adminToken, lessonJid, commitData("Update statement again")))
                .hasFieldOrPropertyWithValue("type", VERSION_LOCAL_CHANGES_OUTDATED)
                .hasMessageContaining("There are newer committed changes.");
        assertBadRequest(() -> versionClient.rebaseVersionLocalChanges(adminToken, lessonJid))
                .hasFieldOrPropertyWithValue("type", VERSION_LOCAL_CHANGES_CONFLICT)
                .hasMessageContaining("Your local changes conflict with the newer committed changes.");

        assertThat(statementClient.getStatement(adminToken, lessonJid, "en-US")).isEqualTo(statement("By admin"));
        assertThat(versionClient.getVersions(adminToken, lessonJid).getData())
                .extracting(CatalogVersion::getTitle)
                .containsExactly("Update statement", "Initial commit");
    }

    @Test
    void restore_version() {
        String lessonJid = createLesson(ADMIN, "lesson").getJid();

        statementClient.updateStatement(adminToken, lessonJid, "en-US", statement("First"));
        versionClient.commitVersionLocalChanges(adminToken, lessonJid, commitData("First"));

        statementClient.updateStatement(adminToken, lessonJid, "en-US", statement("Second"));
        versionClient.commitVersionLocalChanges(adminToken, lessonJid, commitData("Second"));

        String firstHash = versionClient.getVersions(adminToken, lessonJid).getData().get(1).getHash();

        versionClient.restoreVersion(adminToken, lessonJid, firstHash);

        assertThat(statementClient.getStatement(adminToken, lessonJid, "en-US")).isEqualTo(statement("First"));
        assertThat(versionClient.getVersions(adminToken, lessonJid).getData())
                .extracting(CatalogVersion::getTitle)
                .containsExactly("Revert to commit " + firstHash.substring(0, 7), "Second", "First", "Initial commit");
    }

    @Test
    void restore_version__bad_request() {
        String lessonJid = createLesson(ADMIN, "lesson").getJid();

        statementClient.updateStatement(adminToken, lessonJid, "en-US", statement("First"));
        versionClient.commitVersionLocalChanges(adminToken, lessonJid, commitData("First"));

        List<CatalogVersion> versions = versionClient.getVersions(adminToken, lessonJid).getData();
        String latestHash = versions.get(0).getHash();
        String initialHash = versions.get(1).getHash();

        assertBadRequest(() -> versionClient.restoreVersion(adminToken, lessonJid, latestHash))
                .hasMessageContaining("Version '" + latestHash + "' is already the latest one.");

        // A restore replaces the version that local changes were made on.
        statementClient.addStatementLanguage(adminToken, lessonJid, "id-ID");
        assertBadRequest(() -> versionClient.restoreVersion(adminToken, lessonJid, initialHash))
                .hasMessageContaining("Restoring a version is not allowed if there are local changes.");

        assertThat(versionClient.getVersions(adminToken, lessonJid).getData()).isEqualTo(versions);
    }

    @Test
    void restore_version__not_found() {
        String lessonJid = createLesson(ADMIN, "lesson").getJid();

        assertNotFound(() -> versionClient.restoreVersion(adminToken, lessonJid, "bogus"))
                .hasMessageContaining("Version 'bogus' not found.");
    }

    @Test
    void commit_rebase_discard_local_changes__access() {
        String lessonJid = createLesson(ADMIN, "lesson").getJid();
        statementClient.updateStatement(adminToken, lessonJid, "en-US", statement("Title"));

        assertAccess(
                token -> versionClient.hasVersionLocalChanges(token, lessonJid),
                token -> versionClient.rebaseVersionLocalChanges(token, lessonJid),
                token -> versionClient.commitVersionLocalChanges(token, lessonJid, commitData("Commit")),
                token -> versionClient.discardVersionLocalChanges(token, lessonJid))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);
    }

    @Test
    void restore_get_versions__access() {
        String lessonJid = createLesson(ADMIN, "lesson").getJid();
        String versionHash = versionClient.getVersions(adminToken, lessonJid).getData().get(0).getHash();
        statementClient.updateStatement(adminToken, lessonJid, "en-US", statement("Title"));
        versionClient.commitVersionLocalChanges(adminToken, lessonJid, commitData("Commit"));

        assertAccess(
                token -> versionClient.getVersions(token, lessonJid),
                token -> versionClient.restoreVersion(token, lessonJid, versionHash))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);
    }

    private static LessonStatement statement(String title) {
        return new LessonStatement.Builder()
                .title(title)
                .text("<p>" + title + "</p>")
                .build();
    }

    private static LessonVersionCommitData commitData(String title) {
        return new LessonVersionCommitData.Builder()
                .title(title)
                .description("")
                .build();
    }
}

package judgels.api;

import static judgels.api.catalog.problem.ProblemErrors.VERSION_LOCAL_CHANGES_CONFLICT;
import static judgels.api.catalog.problem.ProblemErrors.VERSION_LOCAL_CHANGES_OUTDATED;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import judgels.api.catalog.CatalogVersion;
import judgels.api.catalog.problem.ProblemStatement;
import judgels.api.catalog.problem.version.ProblemVersionCommitData;
import judgels.client.ProblemStatementClient;
import judgels.client.ProblemVersionClient;
import org.junit.jupiter.api.Test;

class ProblemVersionApiIntegrationTests extends BaseCatalogApiIntegrationTests {
    private final ProblemStatementClient statementClient = createClient(ProblemStatementClient.class);
    private final ProblemVersionClient versionClient = createClient(ProblemVersionClient.class);

    @Test
    void commit_discard_local_changes() {
        String problemJid = createProblem(ADMIN, "problem").getJid();

        var response = versionClient.getVersions(adminToken, problemJid);
        assertThat(response.getData()).extracting(CatalogVersion::getTitle).containsExactly("Initial commit");
        assertThat(response.getData().get(0).getUserJid()).isEqualTo(admin.getJid());
        assertThat(response.getData().get(0).getDescription()).isEmpty();
        assertThat(response.getProfilesMap()).containsOnlyKeys(admin.getJid());

        // There is nothing to discard yet, and asking must not start any local changes.
        assertPermitted(() -> versionClient.discardVersionLocalChanges(adminToken, problemJid));
        assertThat(versionClient.hasVersionLocalChanges(adminToken, problemJid)).isFalse();

        ProblemStatement committedStatement = statementClient.getStatement(adminToken, problemJid, "en-US");

        statementClient.updateStatement(adminToken, problemJid, "en-US", statement("Discarded"));
        versionClient.discardVersionLocalChanges(adminToken, problemJid);

        assertThat(versionClient.hasVersionLocalChanges(adminToken, problemJid)).isFalse();
        assertThat(statementClient.getStatement(adminToken, problemJid, "en-US")).isEqualTo(committedStatement);

        statementClient.updateStatement(adminToken, problemJid, "en-US", statement("Committed"));

        // Another editor keeps seeing the committed version until the changes are committed.
        assertThat(statementClient.getStatement(superadminToken, problemJid, "en-US")).isEqualTo(committedStatement);

        versionClient.commitVersionLocalChanges(adminToken, problemJid, new ProblemVersionCommitData.Builder()
                .title("Update statement")
                .description("Reworded the statement.")
                .build());

        assertThat(versionClient.hasVersionLocalChanges(adminToken, problemJid)).isFalse();
        assertThat(statementClient.getStatement(superadminToken, problemJid, "en-US"))
                .isEqualTo(statement("Committed"));

        List<CatalogVersion> versions = versionClient.getVersions(adminToken, problemJid).getData();
        assertThat(versions).extracting(CatalogVersion::getTitle).containsExactly("Update statement", "Initial commit");
        assertThat(versions.get(0).getDescription()).isEqualTo("Reworded the statement.");
        assertThat(versions.get(0).getUserJid()).isEqualTo(admin.getJid());
    }

    @Test
    void rebase_local_changes() {
        String problemJid = createProblem(ADMIN, "problem").getJid();

        // The admin adds a language while the superadmin commits a new statement: the two do not conflict.
        statementClient.addStatementLanguage(adminToken, problemJid, "id-ID");

        statementClient.updateStatement(superadminToken, problemJid, "en-US", statement("By superadmin"));
        versionClient.commitVersionLocalChanges(superadminToken, problemJid, commitData("Update statement"));

        versionClient.rebaseVersionLocalChanges(adminToken, problemJid);

        assertThat(versionClient.hasVersionLocalChanges(adminToken, problemJid)).isTrue();
        assertThat(statementClient.getStatement(adminToken, problemJid, "en-US")).isEqualTo(statement("By superadmin"));

        versionClient.commitVersionLocalChanges(adminToken, problemJid, commitData("Add language"));

        assertThat(versionClient.getVersions(adminToken, problemJid).getData())
                .extracting(CatalogVersion::getTitle)
                .containsExactly("Add language", "Update statement", "Initial commit");
        assertThat(statementClient.getStatementLanguages(superadminToken, problemJid).getEnabledLanguages())
                .containsExactlyInAnyOrder("en-US", "id-ID");
    }

    @Test
    void commit_rebase_local_changes__bad_request() {
        String problemJid = createProblem(ADMIN, "problem").getJid();

        assertBadRequest(() -> versionClient.commitVersionLocalChanges(adminToken, problemJid, commitData("Empty")))
                .hasMessageContaining("There are no local changes.");
        assertBadRequest(() -> versionClient.rebaseVersionLocalChanges(adminToken, problemJid))
                .hasMessageContaining("There are no local changes.");
        assertThat(versionClient.hasVersionLocalChanges(adminToken, problemJid)).isFalse();

        // Both write the same statement, so the admin's changes cannot be rebased.
        statementClient.updateStatement(adminToken, problemJid, "en-US", statement("By admin"));

        statementClient.updateStatement(superadminToken, problemJid, "en-US", statement("By superadmin"));
        versionClient.commitVersionLocalChanges(superadminToken, problemJid, commitData("Update statement"));

        assertBadRequest(() -> versionClient
                .commitVersionLocalChanges(adminToken, problemJid, commitData("Update statement again")))
                .hasFieldOrPropertyWithValue("type", VERSION_LOCAL_CHANGES_OUTDATED)
                .hasMessageContaining("There are newer committed changes.");
        assertBadRequest(() -> versionClient.rebaseVersionLocalChanges(adminToken, problemJid))
                .hasFieldOrPropertyWithValue("type", VERSION_LOCAL_CHANGES_CONFLICT)
                .hasMessageContaining("Your local changes conflict with the newer committed changes.");

        assertThat(statementClient.getStatement(adminToken, problemJid, "en-US")).isEqualTo(statement("By admin"));
        assertThat(versionClient.getVersions(adminToken, problemJid).getData())
                .extracting(CatalogVersion::getTitle)
                .containsExactly("Update statement", "Initial commit");
    }

    @Test
    void restore_version() {
        String problemJid = createProblem(ADMIN, "problem").getJid();

        statementClient.updateStatement(adminToken, problemJid, "en-US", statement("First"));
        versionClient.commitVersionLocalChanges(adminToken, problemJid, commitData("First"));

        statementClient.updateStatement(adminToken, problemJid, "en-US", statement("Second"));
        versionClient.commitVersionLocalChanges(adminToken, problemJid, commitData("Second"));

        String firstHash = versionClient.getVersions(adminToken, problemJid).getData().get(1).getHash();

        versionClient.restoreVersion(adminToken, problemJid, firstHash);

        assertThat(statementClient.getStatement(adminToken, problemJid, "en-US")).isEqualTo(statement("First"));
        assertThat(versionClient.getVersions(adminToken, problemJid).getData())
                .extracting(CatalogVersion::getTitle)
                .containsExactly("Revert to commit " + firstHash.substring(0, 7), "Second", "First", "Initial commit");
    }

    @Test
    void restore_version__bad_request() {
        String problemJid = createProblem(ADMIN, "problem").getJid();

        statementClient.updateStatement(adminToken, problemJid, "en-US", statement("First"));
        versionClient.commitVersionLocalChanges(adminToken, problemJid, commitData("First"));

        List<CatalogVersion> versions = versionClient.getVersions(adminToken, problemJid).getData();
        String latestHash = versions.get(0).getHash();
        String initialHash = versions.get(1).getHash();

        assertBadRequest(() -> versionClient.restoreVersion(adminToken, problemJid, latestHash))
                .hasMessageContaining("Version '" + latestHash + "' is already the latest one.");

        // A restore replaces the version that local changes were made on.
        statementClient.addStatementLanguage(adminToken, problemJid, "id-ID");
        assertBadRequest(() -> versionClient.restoreVersion(adminToken, problemJid, initialHash))
                .hasMessageContaining("Restoring a version is not allowed if there are local changes.");

        assertThat(versionClient.getVersions(adminToken, problemJid).getData()).isEqualTo(versions);
    }

    @Test
    void restore_version__not_found() {
        String problemJid = createProblem(ADMIN, "problem").getJid();

        assertNotFound(() -> versionClient.restoreVersion(adminToken, problemJid, "bogus"))
                .hasMessageContaining("Version 'bogus' not found.");
    }

    @Test
    void commit_rebase_discard_local_changes__access() {
        String problemJid = createProblem(ADMIN, "problem").getJid();
        statementClient.updateStatement(adminToken, problemJid, "en-US", statement("Title"));

        assertAccess(
                token -> versionClient.hasVersionLocalChanges(token, problemJid),
                token -> versionClient.rebaseVersionLocalChanges(token, problemJid),
                token -> versionClient.commitVersionLocalChanges(token, problemJid, commitData("Commit")),
                token -> versionClient.discardVersionLocalChanges(token, problemJid))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);
    }

    @Test
    void restore_get_versions__access() {
        String problemJid = createProblem(ADMIN, "problem").getJid();
        String versionHash = versionClient.getVersions(adminToken, problemJid).getData().get(0).getHash();
        statementClient.updateStatement(adminToken, problemJid, "en-US", statement("Title"));
        versionClient.commitVersionLocalChanges(adminToken, problemJid, commitData("Commit"));

        assertAccess(
                token -> versionClient.getVersions(token, problemJid),
                token -> versionClient.restoreVersion(token, problemJid, versionHash))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);
    }

    private static ProblemStatement statement(String title) {
        return new ProblemStatement.Builder()
                .title(title)
                .text("<p>" + title + "</p>")
                .build();
    }

    private static ProblemVersionCommitData commitData(String title) {
        return new ProblemVersionCommitData.Builder()
                .title(title)
                .description("")
                .build();
    }
}

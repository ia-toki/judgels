package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;

import feign.form.FormData;
import java.io.IOException;
import java.util.Map;
import judgels.api.catalog.CatalogFile;
import judgels.api.catalog.problem.ProblemStatement;
import judgels.client.ProblemStatementClient;
import judgels.client.ProblemVersionClient;
import org.junit.jupiter.api.Test;

class ProblemStatementApiIntegrationTests extends BaseCatalogApiIntegrationTests {
    private final ProblemStatementClient statementClient = createClient(ProblemStatementClient.class);
    private final ProblemVersionClient versionClient = createClient(ProblemVersionClient.class);

    @Test
    void update_get_statement() {
        String problemJid = createProblem(ADMIN, "problem").getJid();

        ProblemStatement defaultStatement = statementClient.getStatement(adminToken, problemJid, null);
        assertThat(defaultStatement.getTitle()).isNotEmpty();
        assertThat(statementClient.getStatement(adminToken, problemJid, "en-US")).isEqualTo(defaultStatement);

        assertThat(versionClient.hasVersionLocalChanges(adminToken, problemJid)).isFalse();

        ProblemStatement statement = new ProblemStatement.Builder()
                .title("Problem A")
                .text("<p>Find the answer.</p>")
                .build();
        statementClient.updateStatement(adminToken, problemJid, "en-US", statement);

        assertThat(statementClient.getStatement(adminToken, problemJid, "en-US")).isEqualTo(statement);
        assertThat(versionClient.hasVersionLocalChanges(adminToken, problemJid)).isTrue();
    }

    @Test
    void update_get_statement__bad_request() {
        String problemJid = createProblem(ADMIN, "problem").getJid();
        ProblemStatement defaultStatement = statementClient.getStatement(adminToken, problemJid, "en-US");
        ProblemStatement statement = new ProblemStatement.Builder().title("Title").text("Text").build();

        assertBadRequest(() -> statementClient.getStatement(adminToken, problemJid, "id-ID"))
                .hasMessageContaining("Language 'id-ID' is not enabled. Enabled: en-US.");
        assertBadRequest(() -> statementClient.updateStatement(adminToken, problemJid, "id-ID", statement))
                .hasMessageContaining("Language 'id-ID' is not enabled. Enabled: en-US.");
        assertThat(statementClient.getStatement(adminToken, problemJid, "en-US")).isEqualTo(defaultStatement);
        assertThat(versionClient.hasVersionLocalChanges(adminToken, problemJid)).isFalse();
    }

    @Test
    void add_enable_disable_statement_languages() {
        String problemJid = createProblem(ADMIN, "problem").getJid();

        var response = statementClient.getStatementLanguages(adminToken, problemJid);
        assertThat(response.getEnabledLanguages()).containsExactly("en-US");
        assertThat(response.getDisabledLanguages()).isEmpty();
        assertThat(response.getDefaultLanguage()).isEqualTo("en-US");

        ProblemStatement statement = statementClient.getStatement(adminToken, problemJid, "en-US");

        statementClient.addStatementLanguage(adminToken, problemJid, "id-ID");
        assertThat(statementClient.getStatement(adminToken, problemJid, "id-ID")).isEqualTo(statement);

        statementClient.disableStatementLanguage(adminToken, problemJid, "id-ID");
        response = statementClient.getStatementLanguages(adminToken, problemJid);
        assertThat(response.getEnabledLanguages()).containsExactly("en-US");
        assertThat(response.getDisabledLanguages()).containsExactly("id-ID");

        assertBadRequest(() -> statementClient.getStatement(adminToken, problemJid, "id-ID"))
                .hasMessageContaining("Language 'id-ID' is not enabled. Enabled: en-US.");

        statementClient.enableStatementLanguage(adminToken, problemJid, "id-ID");
        statementClient.makeStatementLanguageDefault(adminToken, problemJid, "id-ID");
        response = statementClient.getStatementLanguages(adminToken, problemJid);
        assertThat(response.getEnabledLanguages()).containsExactlyInAnyOrder("en-US", "id-ID");
        assertThat(response.getDisabledLanguages()).isEmpty();
        assertThat(response.getDefaultLanguage()).isEqualTo("id-ID");
    }

    @Test
    void add_enable_disable_statement_languages__bad_request() {
        String problemJid = createProblem(ADMIN, "problem").getJid();
        statementClient.addStatementLanguage(adminToken, problemJid, "id-ID");
        statementClient.disableStatementLanguage(adminToken, problemJid, "id-ID");

        assertBadRequest(() -> statementClient.addStatementLanguage(adminToken, problemJid, "id-ID"))
                .hasMessageContaining("Language 'id-ID' is already added.");
        assertBadRequest(() -> statementClient.addStatementLanguage(adminToken, problemJid, "bogus"))
                .hasMessageContaining("Unknown language: 'bogus'.");
        assertBadRequest(() -> statementClient.makeStatementLanguageDefault(adminToken, problemJid, "id-ID"))
                .hasMessageContaining("Language 'id-ID' is not enabled. Enabled: en-US.");
        assertBadRequest(() -> statementClient.disableStatementLanguage(adminToken, problemJid, "en-US"))
                .hasMessageContaining("Language 'en-US' is the default one, so it cannot be disabled.");
        assertBadRequest(() -> statementClient.enableStatementLanguage(adminToken, problemJid, "fr-FR"))
                .hasMessageContaining("Language 'fr-FR' is not added.");

        var response = statementClient.getStatementLanguages(adminToken, problemJid);
        assertThat(response.getEnabledLanguages()).containsExactly("en-US");
        assertThat(response.getDisabledLanguages()).containsExactly("id-ID");
        assertThat(response.getDefaultLanguage()).isEqualTo("en-US");
    }

    @Test
    void upload_download_delete_statement_media_files() throws IOException {
        String problemJid = createProblem(ADMIN, "problem").getJid();

        assertThat(statementClient.getStatementMediaFiles(adminToken, problemJid).getData()).isEmpty();

        statementClient.uploadStatementMediaFile(adminToken, problemJid, file("figure.png", "FIGURE"));
        statementClient.uploadStatementMediaZip(adminToken, problemJid, zipFile("media.zip",
                Map.of("sample.in", "1 2", "sample.out", "3")));

        assertThat(statementClient.getStatementMediaFiles(adminToken, problemJid).getData())
                .extracting(CatalogFile::getName)
                .containsExactly("figure.png", "sample.in", "sample.out");

        try (var response = statementClient.downloadStatementMediaFile(adminToken, problemJid, "figure.png")) {
            assertThat(response.status()).isEqualTo(200);
            assertThat(response.body().asInputStream().readAllBytes()).isEqualTo("FIGURE".getBytes());
        }

        statementClient.deleteStatementMediaFile(adminToken, problemJid, "sample.in");
        assertThat(statementClient.getStatementMediaFiles(adminToken, problemJid).getData())
                .extracting(CatalogFile::getName)
                .containsExactly("figure.png", "sample.out");

        statementClient.deleteStatementMediaFiles(adminToken, problemJid);
        assertThat(statementClient.getStatementMediaFiles(adminToken, problemJid).getData()).isEmpty();
    }

    @Test
    void upload_statement_media_file__bad_request() {
        String problemJid = createProblem(ADMIN, "problem").getJid();

        assertBadRequest(() -> statementClient.uploadStatementMediaFile(adminToken, problemJid, file(".hidden", "X")))
                .hasMessageContaining("Invalid filename: '.hidden'.");
        assertThat(statementClient.getStatementMediaFiles(adminToken, problemJid).getData()).isEmpty();
        assertThat(versionClient.hasVersionLocalChanges(adminToken, problemJid)).isFalse();
    }

    @Test
    void update_get_statement__access() {
        String problemJid = createProblem(ADMIN, "problem").getJid();
        ProblemStatement statement = statementClient.getStatement(adminToken, problemJid, "en-US");

        assertAccess(
                token -> statementClient.getStatement(token, problemJid, "en-US"),
                token -> statementClient.updateStatement(token, problemJid, "en-US", statement))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);
    }

    @Test
    void add_enable_disable_statement_languages__access() {
        String problemJid = createProblem(ADMIN, "problem").getJid();

        assertAccess(
                token -> statementClient.getStatementLanguages(token, problemJid),
                token -> statementClient.addStatementLanguage(token, problemJid, "fr-FR"),
                token -> statementClient.disableStatementLanguage(token, problemJid, "fr-FR"),
                token -> statementClient.enableStatementLanguage(token, problemJid, "fr-FR"),
                token -> statementClient.makeStatementLanguageDefault(token, problemJid, "fr-FR"))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);
    }

    @Test
    void upload_download_delete_statement_media_files__access() throws IOException {
        String problemJid = createProblem(ADMIN, "problem").getJid();
        statementClient.uploadStatementMediaFile(adminToken, problemJid, file("figure.png", "FIGURE"));
        FormData zipFile = zipFile("media.zip", Map.of("a.png", "A"));

        try (var response = statementClient.downloadStatementMediaFile(tokenOf(GUEST), problemJid, "figure.png")) {
            assertThat(response.status()).isEqualTo(401);
        }
        try (var response = statementClient.downloadStatementMediaFile(userToken, problemJid, "figure.png")) {
            assertThat(response.status()).isEqualTo(403);
        }

        assertAccess(
                token -> statementClient.getStatementMediaFiles(token, problemJid),
                token -> statementClient.uploadStatementMediaFile(token, problemJid, file("a.png", "A")),
                token -> statementClient.uploadStatementMediaZip(token, problemJid, zipFile),
                token -> statementClient.deleteStatementMediaFile(token, problemJid, "figure.png"),
                token -> statementClient.deleteStatementMediaFiles(token, problemJid))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);
    }
}

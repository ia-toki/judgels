package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;

import feign.form.FormData;
import java.io.IOException;
import java.util.Map;
import judgels.api.catalog.CatalogFile;
import judgels.api.catalog.lesson.LessonStatement;
import judgels.client.LessonStatementClient;
import judgels.client.LessonVersionClient;
import org.junit.jupiter.api.Test;

class LessonStatementApiIntegrationTests extends BaseCatalogApiIntegrationTests {
    private final LessonStatementClient statementClient = createClient(LessonStatementClient.class);
    private final LessonVersionClient versionClient = createClient(LessonVersionClient.class);

    @Test
    void update_get_statement() {
        String lessonJid = createLesson(ADMIN, "lesson").getJid();

        LessonStatement defaultStatement = statementClient.getStatement(adminToken, lessonJid, null);
        assertThat(defaultStatement.getTitle()).isNotEmpty();
        assertThat(statementClient.getStatement(adminToken, lessonJid, "en-US")).isEqualTo(defaultStatement);

        assertThat(versionClient.hasVersionLocalChanges(adminToken, lessonJid)).isFalse();

        LessonStatement statement = new LessonStatement.Builder()
                .title("Lesson A")
                .text("<p>Read this.</p>")
                .build();
        statementClient.updateStatement(adminToken, lessonJid, "en-US", statement);

        assertThat(statementClient.getStatement(adminToken, lessonJid, "en-US")).isEqualTo(statement);
        assertThat(versionClient.hasVersionLocalChanges(adminToken, lessonJid)).isTrue();
    }

    @Test
    void update_get_statement__bad_request() {
        String lessonJid = createLesson(ADMIN, "lesson").getJid();
        LessonStatement defaultStatement = statementClient.getStatement(adminToken, lessonJid, "en-US");
        LessonStatement statement = new LessonStatement.Builder().title("Title").text("Text").build();

        assertBadRequest(() -> statementClient.getStatement(adminToken, lessonJid, "id-ID"))
                .hasMessageContaining("Language 'id-ID' is not enabled. Enabled: en-US.");
        assertBadRequest(() -> statementClient.updateStatement(adminToken, lessonJid, "id-ID", statement))
                .hasMessageContaining("Language 'id-ID' is not enabled. Enabled: en-US.");
        assertThat(statementClient.getStatement(adminToken, lessonJid, "en-US")).isEqualTo(defaultStatement);
        assertThat(versionClient.hasVersionLocalChanges(adminToken, lessonJid)).isFalse();
    }

    @Test
    void add_enable_disable_statement_languages() {
        String lessonJid = createLesson(ADMIN, "lesson").getJid();

        var response = statementClient.getStatementLanguages(adminToken, lessonJid);
        assertThat(response.getEnabledLanguages()).containsExactly("en-US");
        assertThat(response.getDisabledLanguages()).isEmpty();
        assertThat(response.getDefaultLanguage()).isEqualTo("en-US");

        LessonStatement statement = statementClient.getStatement(adminToken, lessonJid, "en-US");

        statementClient.addStatementLanguage(adminToken, lessonJid, "id-ID");
        assertThat(statementClient.getStatement(adminToken, lessonJid, "id-ID")).isEqualTo(statement);

        statementClient.disableStatementLanguage(adminToken, lessonJid, "id-ID");
        response = statementClient.getStatementLanguages(adminToken, lessonJid);
        assertThat(response.getEnabledLanguages()).containsExactly("en-US");
        assertThat(response.getDisabledLanguages()).containsExactly("id-ID");

        assertBadRequest(() -> statementClient.getStatement(adminToken, lessonJid, "id-ID"))
                .hasMessageContaining("Language 'id-ID' is not enabled. Enabled: en-US.");

        statementClient.enableStatementLanguage(adminToken, lessonJid, "id-ID");
        statementClient.makeStatementLanguageDefault(adminToken, lessonJid, "id-ID");
        response = statementClient.getStatementLanguages(adminToken, lessonJid);
        assertThat(response.getEnabledLanguages()).containsExactlyInAnyOrder("en-US", "id-ID");
        assertThat(response.getDisabledLanguages()).isEmpty();
        assertThat(response.getDefaultLanguage()).isEqualTo("id-ID");
    }

    @Test
    void add_enable_disable_statement_languages__bad_request() {
        String lessonJid = createLesson(ADMIN, "lesson").getJid();
        statementClient.addStatementLanguage(adminToken, lessonJid, "id-ID");
        statementClient.disableStatementLanguage(adminToken, lessonJid, "id-ID");

        assertBadRequest(() -> statementClient.addStatementLanguage(adminToken, lessonJid, "id-ID"))
                .hasMessageContaining("Language 'id-ID' is already added.");
        assertBadRequest(() -> statementClient.addStatementLanguage(adminToken, lessonJid, "bogus"))
                .hasMessageContaining("Unknown language: 'bogus'.");
        assertBadRequest(() -> statementClient.makeStatementLanguageDefault(adminToken, lessonJid, "id-ID"))
                .hasMessageContaining("Language 'id-ID' is not enabled. Enabled: en-US.");
        assertBadRequest(() -> statementClient.disableStatementLanguage(adminToken, lessonJid, "en-US"))
                .hasMessageContaining("Language 'en-US' is the default one, so it cannot be disabled.");
        assertBadRequest(() -> statementClient.enableStatementLanguage(adminToken, lessonJid, "fr-FR"))
                .hasMessageContaining("Language 'fr-FR' is not added.");

        var response = statementClient.getStatementLanguages(adminToken, lessonJid);
        assertThat(response.getEnabledLanguages()).containsExactly("en-US");
        assertThat(response.getDisabledLanguages()).containsExactly("id-ID");
        assertThat(response.getDefaultLanguage()).isEqualTo("en-US");
    }

    @Test
    void upload_download_delete_statement_media_files() throws IOException {
        String lessonJid = createLesson(ADMIN, "lesson").getJid();

        assertThat(statementClient.getStatementMediaFiles(adminToken, lessonJid).getData()).isEmpty();

        statementClient.uploadStatementMediaFile(adminToken, lessonJid, file("figure.png", "FIGURE"));
        statementClient.uploadStatementMediaZip(adminToken, lessonJid, zipFile("media.zip",
                Map.of("sample.in", "1 2", "sample.out", "3")));

        assertThat(statementClient.getStatementMediaFiles(adminToken, lessonJid).getData())
                .extracting(CatalogFile::getName)
                .containsExactly("figure.png", "sample.in", "sample.out");

        try (var response = statementClient.downloadStatementMediaFile(adminToken, lessonJid, "figure.png")) {
            assertThat(response.status()).isEqualTo(200);
            assertThat(response.body().asInputStream().readAllBytes()).isEqualTo("FIGURE".getBytes());
        }

        statementClient.deleteStatementMediaFile(adminToken, lessonJid, "sample.in");
        assertThat(statementClient.getStatementMediaFiles(adminToken, lessonJid).getData())
                .extracting(CatalogFile::getName)
                .containsExactly("figure.png", "sample.out");

        statementClient.deleteStatementMediaFiles(adminToken, lessonJid);
        assertThat(statementClient.getStatementMediaFiles(adminToken, lessonJid).getData()).isEmpty();
    }

    @Test
    void upload_statement_media_file__bad_request() {
        String lessonJid = createLesson(ADMIN, "lesson").getJid();

        assertBadRequest(() -> statementClient.uploadStatementMediaFile(adminToken, lessonJid, file(".hidden", "X")))
                .hasMessageContaining("Invalid filename: '.hidden'.");
        assertThat(statementClient.getStatementMediaFiles(adminToken, lessonJid).getData()).isEmpty();
        assertThat(versionClient.hasVersionLocalChanges(adminToken, lessonJid)).isFalse();
    }

    @Test
    void update_get_statement__access() {
        String lessonJid = createLesson(ADMIN, "lesson").getJid();
        LessonStatement statement = statementClient.getStatement(adminToken, lessonJid, "en-US");

        assertAccess(
                token -> statementClient.getStatement(token, lessonJid, "en-US"),
                token -> statementClient.updateStatement(token, lessonJid, "en-US", statement))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);
    }

    @Test
    void add_enable_disable_statement_languages__access() {
        String lessonJid = createLesson(ADMIN, "lesson").getJid();

        assertAccess(
                token -> statementClient.getStatementLanguages(token, lessonJid),
                token -> statementClient.addStatementLanguage(token, lessonJid, "fr-FR"),
                token -> statementClient.disableStatementLanguage(token, lessonJid, "fr-FR"),
                token -> statementClient.enableStatementLanguage(token, lessonJid, "fr-FR"),
                token -> statementClient.makeStatementLanguageDefault(token, lessonJid, "fr-FR"))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);
    }

    @Test
    void upload_download_delete_statement_media_files__access() throws IOException {
        String lessonJid = createLesson(ADMIN, "lesson").getJid();
        statementClient.uploadStatementMediaFile(adminToken, lessonJid, file("figure.png", "FIGURE"));
        FormData zipFile = zipFile("media.zip", Map.of("a.png", "A"));

        try (var response = statementClient.downloadStatementMediaFile(tokenOf(GUEST), lessonJid, "figure.png")) {
            assertThat(response.status()).isEqualTo(401);
        }
        try (var response = statementClient.downloadStatementMediaFile(userToken, lessonJid, "figure.png")) {
            assertThat(response.status()).isEqualTo(403);
        }

        assertAccess(
                token -> statementClient.getStatementMediaFiles(token, lessonJid),
                token -> statementClient.uploadStatementMediaFile(token, lessonJid, file("a.png", "A")),
                token -> statementClient.uploadStatementMediaZip(token, lessonJid, zipFile),
                token -> statementClient.deleteStatementMediaFile(token, lessonJid, "figure.png"),
                token -> statementClient.deleteStatementMediaFiles(token, lessonJid))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);
    }
}

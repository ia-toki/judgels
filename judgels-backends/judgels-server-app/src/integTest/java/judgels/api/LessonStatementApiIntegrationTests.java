package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;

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
    void update_statement() {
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

        assertBadRequest(() -> statementClient.getStatement(adminToken, lessonJid, "id-ID"));
        assertBadRequest(() -> statementClient.updateStatement(adminToken, lessonJid, "id-ID", statement));
    }

    @Test
    void manage_statement_languages() {
        String lessonJid = createLesson(ADMIN, "lesson").getJid();

        var response = statementClient.getStatementLanguages(adminToken, lessonJid);
        assertThat(response.getEnabledLanguages()).containsExactly("en-US");
        assertThat(response.getDisabledLanguages()).isEmpty();
        assertThat(response.getDefaultLanguage()).isEqualTo("en-US");

        LessonStatement statement = statementClient.getStatement(adminToken, lessonJid, "en-US");

        statementClient.addStatementLanguage(adminToken, lessonJid, "id-ID");
        assertThat(statementClient.getStatement(adminToken, lessonJid, "id-ID")).isEqualTo(statement);

        assertBadRequest(() -> statementClient.addStatementLanguage(adminToken, lessonJid, "id-ID"));
        assertBadRequest(() -> statementClient.addStatementLanguage(adminToken, lessonJid, "bogus"));

        statementClient.disableStatementLanguage(adminToken, lessonJid, "id-ID");
        response = statementClient.getStatementLanguages(adminToken, lessonJid);
        assertThat(response.getEnabledLanguages()).containsExactly("en-US");
        assertThat(response.getDisabledLanguages()).containsExactly("id-ID");

        assertBadRequest(() -> statementClient.getStatement(adminToken, lessonJid, "id-ID"));
        assertBadRequest(() -> statementClient.makeStatementLanguageDefault(adminToken, lessonJid, "id-ID"));
        assertBadRequest(() -> statementClient.disableStatementLanguage(adminToken, lessonJid, "en-US"));
        assertBadRequest(() -> statementClient.enableStatementLanguage(adminToken, lessonJid, "fr-FR"));

        statementClient.enableStatementLanguage(adminToken, lessonJid, "id-ID");
        statementClient.makeStatementLanguageDefault(adminToken, lessonJid, "id-ID");
        response = statementClient.getStatementLanguages(adminToken, lessonJid);
        assertThat(response.getEnabledLanguages()).containsExactlyInAnyOrder("en-US", "id-ID");
        assertThat(response.getDisabledLanguages()).isEmpty();
        assertThat(response.getDefaultLanguage()).isEqualTo("id-ID");
    }

    @Test
    void manage_statement_media_files() throws IOException {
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

        assertBadRequest(() -> statementClient.uploadStatementMediaFile(adminToken, lessonJid, file(".hidden", "X")));

        statementClient.deleteStatementMediaFile(adminToken, lessonJid, "sample.in");
        assertThat(statementClient.getStatementMediaFiles(adminToken, lessonJid).getData())
                .extracting(CatalogFile::getName)
                .containsExactly("figure.png", "sample.out");

        statementClient.deleteStatementMediaFiles(adminToken, lessonJid);
        assertThat(statementClient.getStatementMediaFiles(adminToken, lessonJid).getData()).isEmpty();
    }

    @Test
    void access() {
        String lessonJid = createLesson(ADMIN, "lesson").getJid();
        LessonStatement statement = statementClient.getStatement(adminToken, lessonJid, "en-US");

        assertAccess(
                token -> statementClient.getStatement(token, lessonJid, "en-US"),
                token -> statementClient.updateStatement(token, lessonJid, "en-US", statement),
                token -> statementClient.getStatementLanguages(token, lessonJid),
                token -> statementClient.addStatementLanguage(token, lessonJid, "fr-FR"),
                token -> statementClient.enableStatementLanguage(token, lessonJid, "en-US"),
                token -> statementClient.disableStatementLanguage(token, lessonJid, "en-US"),
                token -> statementClient.makeStatementLanguageDefault(token, lessonJid, "en-US"),
                token -> statementClient.getStatementMediaFiles(token, lessonJid),
                token -> statementClient.uploadStatementMediaFile(token, lessonJid, file("a.png", "A")),
                token -> statementClient.uploadStatementMediaZip(token, lessonJid, file("a.zip", "A")),
                token -> statementClient.deleteStatementMediaFile(token, lessonJid, "figure.png"),
                token -> statementClient.deleteStatementMediaFiles(token, lessonJid))
                .forbidden(USER);

        try (var response = statementClient.downloadStatementMediaFile(userToken, lessonJid, "figure.png")) {
            assertThat(response.status()).isEqualTo(403);
        }
    }
}

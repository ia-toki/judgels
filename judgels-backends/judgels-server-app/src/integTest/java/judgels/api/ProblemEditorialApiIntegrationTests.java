package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;

import feign.form.FormData;
import java.io.IOException;
import java.util.Map;
import judgels.api.catalog.CatalogFile;
import judgels.api.catalog.problem.editorial.ProblemEditorial;
import judgels.api.catalog.problem.editorial.ProblemEditorialCreateData;
import judgels.client.ProblemEditorialClient;
import judgels.client.ProblemVersionClient;
import org.junit.jupiter.api.Test;

class ProblemEditorialApiIntegrationTests extends BaseCatalogApiIntegrationTests {
    private final ProblemEditorialClient editorialClient = createClient(ProblemEditorialClient.class);
    private final ProblemVersionClient versionClient = createClient(ProblemVersionClient.class);

    @Test
    void create_update_get_editorial() {
        String problemJid = createProblem(ADMIN, "problem").getJid();

        assertThat(editorialClient.hasEditorial(adminToken, problemJid)).isFalse();

        editorialClient.createEditorial(adminToken, problemJid, createData("en-US"));

        assertThat(editorialClient.hasEditorial(adminToken, problemJid)).isTrue();
        assertThat(versionClient.hasVersionLocalChanges(adminToken, problemJid)).isTrue();
        assertThat(editorialClient.getEditorial(adminToken, problemJid, null)).isEqualTo(editorial(""));

        ProblemEditorial editorial = editorial("<p>Sort the array.</p>");
        editorialClient.updateEditorial(adminToken, problemJid, "en-US", editorial);

        assertThat(editorialClient.getEditorial(adminToken, problemJid, "en-US")).isEqualTo(editorial);
        assertThat(editorialClient.getEditorial(adminToken, problemJid, null)).isEqualTo(editorial);
    }

    @Test
    void create_update_get_editorial__bad_request() {
        String problemJid = createProblem(ADMIN, "problem").getJid();

        assertBadRequest(() -> editorialClient.createEditorial(adminToken, problemJid, createData("bogus")))
                .hasMessageContaining("Unknown language: 'bogus'.");
        assertThat(editorialClient.hasEditorial(adminToken, problemJid)).isFalse();
        assertThat(versionClient.hasVersionLocalChanges(adminToken, problemJid)).isFalse();

        editorialClient.createEditorial(adminToken, problemJid, createData("en-US"));
        ProblemEditorial editorial = editorial("<p>Sort the array.</p>");
        editorialClient.updateEditorial(adminToken, problemJid, "en-US", editorial);

        assertBadRequest(() -> editorialClient.createEditorial(adminToken, problemJid, createData("en-US")))
                .hasMessageContaining("The problem already has an editorial.");
        assertBadRequest(() -> editorialClient.getEditorial(adminToken, problemJid, "id-ID"))
                .hasMessageContaining("Language 'id-ID' is not enabled. Enabled: en-US.");
        assertBadRequest(() -> editorialClient.updateEditorial(adminToken, problemJid, "id-ID", editorial("X")))
                .hasMessageContaining("Language 'id-ID' is not enabled. Enabled: en-US.");
        assertThat(editorialClient.getEditorial(adminToken, problemJid, null)).isEqualTo(editorial);
    }

    @Test
    void update_get_editorial__not_found() {
        String problemJid = createProblem(ADMIN, "problem").getJid();

        assertNotFound(() -> editorialClient.getEditorial(adminToken, problemJid, null))
                .hasMessageContaining("The problem has no editorial.");
        assertNotFound(() -> editorialClient.getEditorialLanguages(adminToken, problemJid))
                .hasMessageContaining("The problem has no editorial.");
        assertNotFound(() -> editorialClient.getEditorialMediaFiles(adminToken, problemJid))
                .hasMessageContaining("The problem has no editorial.");
        assertNotFound(() -> editorialClient.updateEditorial(adminToken, problemJid, "en-US", editorial("<p>X</p>")))
                .hasMessageContaining("The problem has no editorial.");
        assertThat(editorialClient.hasEditorial(adminToken, problemJid)).isFalse();
        assertThat(versionClient.hasVersionLocalChanges(adminToken, problemJid)).isFalse();
    }

    @Test
    void add_enable_disable_editorial_languages() {
        String problemJid = createProblem(ADMIN, "problem").getJid();

        editorialClient.createEditorial(adminToken, problemJid, createData("en-US"));

        var response = editorialClient.getEditorialLanguages(adminToken, problemJid);
        assertThat(response.getEnabledLanguages()).containsExactly("en-US");
        assertThat(response.getDisabledLanguages()).isEmpty();
        assertThat(response.getDefaultLanguage()).isEqualTo("en-US");

        editorialClient.updateEditorial(adminToken, problemJid, "en-US", editorial("<p>Sort the array.</p>"));

        editorialClient.addEditorialLanguage(adminToken, problemJid, "id-ID");
        assertThat(editorialClient.getEditorial(adminToken, problemJid, "id-ID")).isEqualTo(editorial(""));

        editorialClient.disableEditorialLanguage(adminToken, problemJid, "id-ID");
        response = editorialClient.getEditorialLanguages(adminToken, problemJid);
        assertThat(response.getEnabledLanguages()).containsExactly("en-US");
        assertThat(response.getDisabledLanguages()).containsExactly("id-ID");

        assertBadRequest(() -> editorialClient.getEditorial(adminToken, problemJid, "id-ID"))
                .hasMessageContaining("Language 'id-ID' is not enabled. Enabled: en-US.");

        editorialClient.enableEditorialLanguage(adminToken, problemJid, "id-ID");
        editorialClient.makeEditorialLanguageDefault(adminToken, problemJid, "id-ID");
        response = editorialClient.getEditorialLanguages(adminToken, problemJid);
        assertThat(response.getEnabledLanguages()).containsExactlyInAnyOrder("en-US", "id-ID");
        assertThat(response.getDisabledLanguages()).isEmpty();
        assertThat(response.getDefaultLanguage()).isEqualTo("id-ID");
    }

    @Test
    void add_enable_disable_editorial_languages__bad_request() {
        String problemJid = createProblem(ADMIN, "problem").getJid();
        editorialClient.createEditorial(adminToken, problemJid, createData("en-US"));
        editorialClient.addEditorialLanguage(adminToken, problemJid, "id-ID");
        editorialClient.disableEditorialLanguage(adminToken, problemJid, "id-ID");

        assertBadRequest(() -> editorialClient.addEditorialLanguage(adminToken, problemJid, "id-ID"))
                .hasMessageContaining("Language 'id-ID' is already added.");
        assertBadRequest(() -> editorialClient.addEditorialLanguage(adminToken, problemJid, "bogus"))
                .hasMessageContaining("Unknown language: 'bogus'.");
        assertBadRequest(() -> editorialClient.makeEditorialLanguageDefault(adminToken, problemJid, "id-ID"))
                .hasMessageContaining("Language 'id-ID' is not enabled. Enabled: en-US.");
        assertBadRequest(() -> editorialClient.disableEditorialLanguage(adminToken, problemJid, "en-US"))
                .hasMessageContaining("Language 'en-US' is the default one, so it cannot be disabled.");
        assertBadRequest(() -> editorialClient.enableEditorialLanguage(adminToken, problemJid, "fr-FR"))
                .hasMessageContaining("Language 'fr-FR' is not added.");

        var response = editorialClient.getEditorialLanguages(adminToken, problemJid);
        assertThat(response.getEnabledLanguages()).containsExactly("en-US");
        assertThat(response.getDisabledLanguages()).containsExactly("id-ID");
        assertThat(response.getDefaultLanguage()).isEqualTo("en-US");
    }

    @Test
    void upload_download_delete_editorial_media_files() throws IOException {
        String problemJid = createProblem(ADMIN, "problem").getJid();

        editorialClient.createEditorial(adminToken, problemJid, createData("en-US"));

        assertThat(editorialClient.getEditorialMediaFiles(adminToken, problemJid).getData()).isEmpty();

        editorialClient.uploadEditorialMediaFile(adminToken, problemJid, file("figure.png", "FIGURE"));
        editorialClient.uploadEditorialMediaZip(adminToken, problemJid, zipFile("media.zip",
                Map.of("graph.png", "GRAPH", "tree.png", "TREE")));

        assertThat(editorialClient.getEditorialMediaFiles(adminToken, problemJid).getData())
                .extracting(CatalogFile::getName)
                .containsExactly("figure.png", "graph.png", "tree.png");

        try (var response = editorialClient.downloadEditorialMediaFile(adminToken, problemJid, "figure.png")) {
            assertThat(response.status()).isEqualTo(200);
            assertThat(response.body().asInputStream().readAllBytes()).isEqualTo("FIGURE".getBytes());
        }

        editorialClient.deleteEditorialMediaFile(adminToken, problemJid, "graph.png");
        assertThat(editorialClient.getEditorialMediaFiles(adminToken, problemJid).getData())
                .extracting(CatalogFile::getName)
                .containsExactly("figure.png", "tree.png");

        editorialClient.deleteEditorialMediaFiles(adminToken, problemJid);
        assertThat(editorialClient.getEditorialMediaFiles(adminToken, problemJid).getData()).isEmpty();
    }

    @Test
    void upload_editorial_media_file__bad_request() {
        String problemJid = createProblem(ADMIN, "problem").getJid();
        editorialClient.createEditorial(adminToken, problemJid, createData("en-US"));

        assertBadRequest(() -> editorialClient.uploadEditorialMediaFile(adminToken, problemJid, file(".hidden", "X")))
                .hasMessageContaining("Invalid filename: '.hidden'.");
        assertThat(editorialClient.getEditorialMediaFiles(adminToken, problemJid).getData()).isEmpty();
    }

    @Test
    void create_update_get_editorial__access() {
        String problemJid = createProblem(ADMIN, "problem").getJid();

        assertAccess(
                token -> editorialClient.createEditorial(token, problemJid, createData("en-US")),
                token -> editorialClient.hasEditorial(token, problemJid),
                token -> editorialClient.getEditorial(token, problemJid, "en-US"),
                token -> editorialClient.updateEditorial(token, problemJid, "en-US", editorial("X")))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);
    }

    @Test
    void add_enable_disable_editorial_languages__access() {
        String problemJid = createProblem(ADMIN, "problem").getJid();
        editorialClient.createEditorial(adminToken, problemJid, createData("en-US"));

        assertAccess(
                token -> editorialClient.getEditorialLanguages(token, problemJid),
                token -> editorialClient.addEditorialLanguage(token, problemJid, "fr-FR"),
                token -> editorialClient.disableEditorialLanguage(token, problemJid, "fr-FR"),
                token -> editorialClient.enableEditorialLanguage(token, problemJid, "fr-FR"),
                token -> editorialClient.makeEditorialLanguageDefault(token, problemJid, "fr-FR"))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);
    }

    @Test
    void upload_download_delete_editorial_media_files__access() throws IOException {
        String problemJid = createProblem(ADMIN, "problem").getJid();
        editorialClient.createEditorial(adminToken, problemJid, createData("en-US"));
        editorialClient.uploadEditorialMediaFile(adminToken, problemJid, file("figure.png", "FIGURE"));
        FormData zipFile = zipFile("media.zip", Map.of("a.png", "A"));

        try (var response = editorialClient.downloadEditorialMediaFile(tokenOf(GUEST), problemJid, "figure.png")) {
            assertThat(response.status()).isEqualTo(401);
        }
        try (var response = editorialClient.downloadEditorialMediaFile(userToken, problemJid, "figure.png")) {
            assertThat(response.status()).isEqualTo(403);
        }

        assertAccess(
                token -> editorialClient.getEditorialMediaFiles(token, problemJid),
                token -> editorialClient.uploadEditorialMediaFile(token, problemJid, file("a.png", "A")),
                token -> editorialClient.uploadEditorialMediaZip(token, problemJid, zipFile),
                token -> editorialClient.deleteEditorialMediaFile(token, problemJid, "figure.png"),
                token -> editorialClient.deleteEditorialMediaFiles(token, problemJid))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);
    }

    private static ProblemEditorialCreateData createData(String initialLanguage) {
        return new ProblemEditorialCreateData.Builder().initialLanguage(initialLanguage).build();
    }

    private static ProblemEditorial editorial(String text) {
        return new ProblemEditorial.Builder().text(text).build();
    }
}

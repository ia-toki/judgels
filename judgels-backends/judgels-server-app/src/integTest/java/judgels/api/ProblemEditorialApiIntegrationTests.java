package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;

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
        assertNotFound(() -> editorialClient.getEditorial(adminToken, problemJid, null));
        assertNotFound(() -> editorialClient.getEditorialLanguages(adminToken, problemJid));
        assertNotFound(() -> editorialClient.getEditorialMediaFiles(adminToken, problemJid));
        assertNotFound(() -> editorialClient.updateEditorial(adminToken, problemJid, "en-US", editorial("<p>X</p>")));

        assertBadRequest(() -> editorialClient.createEditorial(adminToken, problemJid, createData("bogus")));

        editorialClient.createEditorial(adminToken, problemJid, createData("en-US"));

        assertThat(editorialClient.hasEditorial(adminToken, problemJid)).isTrue();
        assertThat(versionClient.hasVersionLocalChanges(adminToken, problemJid)).isTrue();
        assertThat(editorialClient.getEditorial(adminToken, problemJid, null)).isEqualTo(editorial(""));

        assertBadRequest(() -> editorialClient.createEditorial(adminToken, problemJid, createData("en-US")));

        ProblemEditorial editorial = editorial("<p>Sort the array.</p>");
        editorialClient.updateEditorial(adminToken, problemJid, "en-US", editorial);

        assertThat(editorialClient.getEditorial(adminToken, problemJid, "en-US")).isEqualTo(editorial);
        assertThat(editorialClient.getEditorial(adminToken, problemJid, null)).isEqualTo(editorial);

        assertBadRequest(() -> editorialClient.getEditorial(adminToken, problemJid, "id-ID"));
        assertBadRequest(() -> editorialClient.updateEditorial(adminToken, problemJid, "id-ID", editorial));
    }

    @Test
    void manage_editorial_languages() {
        String problemJid = createProblem(ADMIN, "problem").getJid();

        editorialClient.createEditorial(adminToken, problemJid, createData("en-US"));

        var response = editorialClient.getEditorialLanguages(adminToken, problemJid);
        assertThat(response.getEnabledLanguages()).containsExactly("en-US");
        assertThat(response.getDisabledLanguages()).isEmpty();
        assertThat(response.getDefaultLanguage()).isEqualTo("en-US");

        editorialClient.updateEditorial(adminToken, problemJid, "en-US", editorial("<p>Sort the array.</p>"));

        editorialClient.addEditorialLanguage(adminToken, problemJid, "id-ID");
        assertThat(editorialClient.getEditorial(adminToken, problemJid, "id-ID")).isEqualTo(editorial(""));

        assertBadRequest(() -> editorialClient.addEditorialLanguage(adminToken, problemJid, "id-ID"));
        assertBadRequest(() -> editorialClient.addEditorialLanguage(adminToken, problemJid, "bogus"));

        editorialClient.disableEditorialLanguage(adminToken, problemJid, "id-ID");
        response = editorialClient.getEditorialLanguages(adminToken, problemJid);
        assertThat(response.getEnabledLanguages()).containsExactly("en-US");
        assertThat(response.getDisabledLanguages()).containsExactly("id-ID");

        assertBadRequest(() -> editorialClient.getEditorial(adminToken, problemJid, "id-ID"));
        assertBadRequest(() -> editorialClient.makeEditorialLanguageDefault(adminToken, problemJid, "id-ID"));
        assertBadRequest(() -> editorialClient.disableEditorialLanguage(adminToken, problemJid, "en-US"));
        assertBadRequest(() -> editorialClient.enableEditorialLanguage(adminToken, problemJid, "fr-FR"));

        editorialClient.enableEditorialLanguage(adminToken, problemJid, "id-ID");
        editorialClient.makeEditorialLanguageDefault(adminToken, problemJid, "id-ID");
        response = editorialClient.getEditorialLanguages(adminToken, problemJid);
        assertThat(response.getEnabledLanguages()).containsExactlyInAnyOrder("en-US", "id-ID");
        assertThat(response.getDisabledLanguages()).isEmpty();
        assertThat(response.getDefaultLanguage()).isEqualTo("id-ID");
    }

    @Test
    void manage_editorial_media_files() throws IOException {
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

        assertBadRequest(() -> editorialClient.uploadEditorialMediaFile(adminToken, problemJid, file(".hidden", "X")));

        editorialClient.deleteEditorialMediaFile(adminToken, problemJid, "graph.png");
        assertThat(editorialClient.getEditorialMediaFiles(adminToken, problemJid).getData())
                .extracting(CatalogFile::getName)
                .containsExactly("figure.png", "tree.png");

        editorialClient.deleteEditorialMediaFiles(adminToken, problemJid);
        assertThat(editorialClient.getEditorialMediaFiles(adminToken, problemJid).getData()).isEmpty();
    }

    @Test
    void access() {
        String problemJid = createProblem(ADMIN, "problem").getJid();
        String otherProblemJid = createProblem(ADMIN, "other-problem").getJid();
        editorialClient.createEditorial(adminToken, problemJid, createData("en-US"));

        assertAccess(
                token -> editorialClient.createEditorial(token, otherProblemJid, createData("en-US")),
                token -> editorialClient.hasEditorial(token, problemJid),
                token -> editorialClient.getEditorial(token, problemJid, "en-US"),
                token -> editorialClient.updateEditorial(token, problemJid, "en-US", editorial("X")),
                token -> editorialClient.getEditorialLanguages(token, problemJid),
                token -> editorialClient.addEditorialLanguage(token, problemJid, "fr-FR"),
                token -> editorialClient.enableEditorialLanguage(token, problemJid, "en-US"),
                token -> editorialClient.disableEditorialLanguage(token, problemJid, "en-US"),
                token -> editorialClient.makeEditorialLanguageDefault(token, problemJid, "en-US"),
                token -> editorialClient.getEditorialMediaFiles(token, problemJid),
                token -> editorialClient.uploadEditorialMediaFile(token, problemJid, file("a.png", "A")),
                token -> editorialClient.uploadEditorialMediaZip(token, problemJid, file("a.zip", "A")),
                token -> editorialClient.deleteEditorialMediaFile(token, problemJid, "figure.png"),
                token -> editorialClient.deleteEditorialMediaFiles(token, problemJid))
                .forbidden(USER);

        try (var response = editorialClient.downloadEditorialMediaFile(userToken, problemJid, "figure.png")) {
            assertThat(response.status()).isEqualTo(403);
        }
    }

    private static ProblemEditorialCreateData createData(String initialLanguage) {
        return new ProblemEditorialCreateData.Builder().initialLanguage(initialLanguage).build();
    }

    private static ProblemEditorial editorial(String text) {
        return new ProblemEditorial.Builder().text(text).build();
    }
}

package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import feign.form.FormData;
import java.io.IOException;
import java.util.Map;
import java.util.Set;
import judgels.api.catalog.CatalogFile;
import judgels.api.catalog.problem.programming.grading.ProblemGradingConfig;
import judgels.api.catalog.problem.programming.grading.ProblemGradingEngineUpdateData;
import judgels.client.ProblemGradingClient;
import judgels.client.ProblemVersionClient;
import judgels.grading.api.LanguageRestriction;
import org.junit.jupiter.api.Test;

class ProblemGradingApiIntegrationTests extends BaseCatalogApiIntegrationTests {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final ProblemGradingClient gradingClient = createClient(ProblemGradingClient.class);
    private final ProblemVersionClient versionClient = createClient(ProblemVersionClient.class);

    @Test
    void update_get_grading_engine_and_config() throws IOException {
        String problemJid = createProblem(ADMIN, "problem").getJid();

        ProblemGradingConfig gradingConfig = gradingClient.getGradingConfig(adminToken, problemJid);
        assertThat(gradingConfig.getEngine()).isEqualTo("Batch");
        assertThat(versionClient.hasVersionLocalChanges(adminToken, problemJid)).isFalse();

        ObjectNode config = gradingConfig.getConfig().deepCopy();
        config.put("timeLimit", 3000);
        config.putObject("scoringConfig").put("roundingMode", "FLOOR");
        config.set("testData", MAPPER.readTree("["
                + "{\"id\":0,\"testCases\":["
                + "{\"input\":\"sample_1.in\",\"output\":\"sample_1.out\",\"subtaskIds\":[0]}]},"
                + "{\"id\":-1,\"testCases\":[{\"input\":\"1.in\",\"output\":\"1.out\",\"subtaskIds\":[-1]}]}]"));
        ProblemGradingConfig newGradingConfig =
                new ProblemGradingConfig.Builder().engine("Batch").config(config).build();
        gradingClient.updateGradingConfig(adminToken, problemJid, newGradingConfig);

        assertThat(gradingClient.getGradingConfig(adminToken, problemJid)).isEqualTo(newGradingConfig);
        assertThat(versionClient.hasVersionLocalChanges(adminToken, problemJid)).isTrue();

        // Setting the same engine keeps the config.
        gradingClient.updateGradingEngine(adminToken, problemJid, engineData("Batch"));
        assertThat(gradingClient.getGradingConfig(adminToken, problemJid)).isEqualTo(newGradingConfig);

        gradingClient.updateGradingEngine(adminToken, problemJid, engineData("BatchWithSubtasks"));
        gradingConfig = gradingClient.getGradingConfig(adminToken, problemJid);
        assertThat(gradingConfig.getEngine()).isEqualTo("BatchWithSubtasks");
        assertThat(gradingConfig.getConfig().get("timeLimit").asInt()).isEqualTo(2000);
        assertThat(gradingConfig.getConfig().has("subtaskPoints")).isTrue();
    }

    @Test
    void update_grading_engine_and_config__bad_request() {
        String problemJid = createProblem(ADMIN, "problem").getJid();
        ProblemGradingConfig gradingConfig = gradingClient.getGradingConfig(adminToken, problemJid);

        // The config must be for the engine of the problem, and parsable by it.
        assertBadRequest(() -> gradingClient.updateGradingConfig(
                adminToken,
                problemJid,
                new ProblemGradingConfig.Builder()
                        .engine("Interactive")
                        .config(gradingConfig.getConfig())
                        .build()))
                .hasMessageContaining("The grading engine of the problem is 'Batch', not 'Interactive'.");
        assertBadRequest(() -> gradingClient.updateGradingConfig(
                adminToken,
                problemJid,
                new ProblemGradingConfig.Builder()
                        .engine("Batch")
                        .config(MAPPER.readTree("{\"timeLimit\":\"fast\"}"))
                        .build()))
                .hasMessageContaining("Field 'config.timeLimit' has an invalid value");

        assertBadRequest(() -> gradingClient.updateGradingEngine(adminToken, problemJid, engineData("bogus")))
                .hasMessageContaining("Unknown grading engine: 'bogus'.");

        assertThat(gradingClient.getGradingConfig(adminToken, problemJid)).isEqualTo(gradingConfig);
        assertThat(versionClient.hasVersionLocalChanges(adminToken, problemJid)).isFalse();
    }

    @Test
    void get_grading_config__not_found() {
        String problemJid = createBundleProblem(ADMIN, "problem").getJid();

        assertNotFound(() -> gradingClient.getGradingConfig(adminToken, problemJid))
                .hasMessageContaining("The problem is not a programming problem.");
    }

    @Test
    void auto_populate_grading_config() throws IOException {
        String problemJid = createProblem(ADMIN, "problem").getJid();

        gradingClient.uploadGradingTestDataZip(adminToken, problemJid, zipFile("testdata.zip",
                Map.of("sample_1.in", "1", "sample_1.out", "1", "1.in", "2", "1.out", "2")));

        JsonNode before = gradingClient.getGradingConfig(adminToken, problemJid).getConfig();

        ProblemGradingConfig proposed = gradingClient.autoPopulateGradingConfig(adminToken, problemJid);
        assertThat(proposed.getEngine()).isEqualTo("Batch");
        assertThat(proposed.getConfig().get("testData")).isEqualTo(MAPPER.readTree("["
                + "{\"id\":0,\"testCases\":["
                + "{\"input\":\"sample_1.in\",\"output\":\"sample_1.out\",\"subtaskIds\":[0]}]},"
                + "{\"id\":-1,\"testCases\":[{\"input\":\"1.in\",\"output\":\"1.out\",\"subtaskIds\":[-1]}]}]"));

        // The proposal is not saved.
        assertThat(gradingClient.getGradingConfig(adminToken, problemJid).getConfig()).isEqualTo(before);
    }

    @Test
    void upload_download_delete_grading_test_data_files() throws IOException {
        String problemJid = createProblem(ADMIN, "problem").getJid();

        assertThat(gradingClient.getGradingTestDataFiles(adminToken, problemJid).getData()).isEmpty();

        gradingClient.uploadGradingTestDataFile(adminToken, problemJid, file("1.in", "INPUT"));
        gradingClient.uploadGradingTestDataZip(adminToken, problemJid, zipFile("testdata.zip",
                Map.of("1.out", "OUTPUT", "2.in", "INPUT")));

        assertThat(gradingClient.getGradingTestDataFiles(adminToken, problemJid).getData())
                .extracting(CatalogFile::getName)
                .containsExactly("1.in", "1.out", "2.in");
        assertThat(versionClient.hasVersionLocalChanges(adminToken, problemJid)).isTrue();

        try (var response = gradingClient.downloadGradingTestDataFile(adminToken, problemJid, "1.in")) {
            assertThat(response.status()).isEqualTo(200);
            assertThat(response.body().asInputStream().readAllBytes()).isEqualTo("INPUT".getBytes());
        }

        gradingClient.deleteGradingTestDataFile(adminToken, problemJid, "2.in");
        assertThat(gradingClient.getGradingTestDataFiles(adminToken, problemJid).getData())
                .extracting(CatalogFile::getName)
                .containsExactly("1.in", "1.out");

        gradingClient.deleteGradingTestDataFiles(adminToken, problemJid);
        assertThat(gradingClient.getGradingTestDataFiles(adminToken, problemJid).getData()).isEmpty();
    }

    @Test
    void upload_grading_test_data_file__bad_request() {
        String problemJid = createProblem(ADMIN, "problem").getJid();

        assertBadRequest(() -> gradingClient.uploadGradingTestDataFile(adminToken, problemJid, file(".hidden", "X")))
                .hasMessageContaining("Invalid filename: '.hidden'.");
        assertThat(gradingClient.getGradingTestDataFiles(adminToken, problemJid).getData()).isEmpty();
        assertThat(versionClient.hasVersionLocalChanges(adminToken, problemJid)).isFalse();
    }

    @Test
    void upload_download_delete_grading_helper_files() throws IOException {
        String problemJid = createProblem(ADMIN, "problem").getJid();

        assertThat(gradingClient.getGradingHelperFiles(adminToken, problemJid).getData()).isEmpty();

        gradingClient.uploadGradingHelperFile(adminToken, problemJid, file("scorer.cpp", "SCORER"));
        gradingClient.uploadGradingHelperZip(adminToken, problemJid, zipFile("helpers.zip",
                Map.of("communicator.cpp", "COMMUNICATOR")));

        assertThat(gradingClient.getGradingHelperFiles(adminToken, problemJid).getData())
                .extracting(CatalogFile::getName)
                .containsExactly("communicator.cpp", "scorer.cpp");

        try (var response = gradingClient.downloadGradingHelperFile(adminToken, problemJid, "scorer.cpp")) {
            assertThat(response.status()).isEqualTo(200);
            assertThat(response.body().asInputStream().readAllBytes()).isEqualTo("SCORER".getBytes());
        }

        gradingClient.deleteGradingHelperFile(adminToken, problemJid, "communicator.cpp");
        assertThat(gradingClient.getGradingHelperFiles(adminToken, problemJid).getData())
                .extracting(CatalogFile::getName)
                .containsExactly("scorer.cpp");

        gradingClient.deleteGradingHelperFiles(adminToken, problemJid);
        assertThat(gradingClient.getGradingHelperFiles(adminToken, problemJid).getData()).isEmpty();
    }

    @Test
    void update_get_grading_language_restriction() {
        String problemJid = createProblem(ADMIN, "problem").getJid();

        assertThat(gradingClient.getGradingLanguageRestriction(adminToken, problemJid))
                .isEqualTo(LanguageRestriction.noRestriction());

        LanguageRestriction restriction = LanguageRestriction.of(Set.of("Cpp17", "Python3"));
        gradingClient.updateGradingLanguageRestriction(adminToken, problemJid, restriction);
        assertThat(gradingClient.getGradingLanguageRestriction(adminToken, problemJid)).isEqualTo(restriction);
    }

    @Test
    void update_grading_language_restriction__bad_request() {
        String problemJid = createProblem(ADMIN, "problem").getJid();

        assertBadRequest(() -> gradingClient.updateGradingLanguageRestriction(
                adminToken,
                problemJid,
                LanguageRestriction.of(Set.of("bogus"))))
                .hasMessageContaining("Unknown grading languages: bogus.");
        assertThat(gradingClient.getGradingLanguageRestriction(adminToken, problemJid))
                .isEqualTo(LanguageRestriction.noRestriction());
        assertThat(versionClient.hasVersionLocalChanges(adminToken, problemJid)).isFalse();
    }

    @Test
    void update_get_grading_engine_and_config__access() {
        String problemJid = createProblem(ADMIN, "problem").getJid();
        ProblemGradingConfig config = gradingClient.getGradingConfig(adminToken, problemJid);

        assertAccess(
                token -> gradingClient.getGradingConfig(token, problemJid),
                token -> gradingClient.updateGradingConfig(token, problemJid, config),
                token -> gradingClient.updateGradingEngine(token, problemJid, engineData("Batch")),
                token -> gradingClient.autoPopulateGradingConfig(token, problemJid))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);
    }

    @Test
    void upload_download_delete_grading_test_data_files__access() throws IOException {
        String problemJid = createProblem(ADMIN, "problem").getJid();
        gradingClient.uploadGradingTestDataFile(adminToken, problemJid, file("1.in", "A"));
        FormData zipFile = zipFile("a.zip", Map.of("2.in", "A"));

        try (var response = gradingClient.downloadGradingTestDataFile(tokenOf(GUEST), problemJid, "1.in")) {
            assertThat(response.status()).isEqualTo(401);
        }
        try (var response = gradingClient.downloadGradingTestDataFile(userToken, problemJid, "1.in")) {
            assertThat(response.status()).isEqualTo(403);
        }

        assertAccess(
                token -> gradingClient.getGradingTestDataFiles(token, problemJid),
                token -> gradingClient.uploadGradingTestDataFile(token, problemJid, file("3.in", "A")),
                token -> gradingClient.uploadGradingTestDataZip(token, problemJid, zipFile),
                token -> gradingClient.deleteGradingTestDataFile(token, problemJid, "1.in"),
                token -> gradingClient.deleteGradingTestDataFiles(token, problemJid))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);
    }

    @Test
    void upload_download_delete_grading_helper_files__access() throws IOException {
        String problemJid = createProblem(ADMIN, "problem").getJid();
        gradingClient.uploadGradingHelperFile(adminToken, problemJid, file("scorer.cpp", "A"));
        FormData zipFile = zipFile("a.zip", Map.of("communicator.cpp", "A"));

        try (var response = gradingClient.downloadGradingHelperFile(tokenOf(GUEST), problemJid, "scorer.cpp")) {
            assertThat(response.status()).isEqualTo(401);
        }
        try (var response = gradingClient.downloadGradingHelperFile(userToken, problemJid, "scorer.cpp")) {
            assertThat(response.status()).isEqualTo(403);
        }

        assertAccess(
                token -> gradingClient.getGradingHelperFiles(token, problemJid),
                token -> gradingClient.uploadGradingHelperFile(token, problemJid, file("a.cpp", "A")),
                token -> gradingClient.uploadGradingHelperZip(token, problemJid, zipFile),
                token -> gradingClient.deleteGradingHelperFile(token, problemJid, "scorer.cpp"),
                token -> gradingClient.deleteGradingHelperFiles(token, problemJid))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);
    }

    @Test
    void update_get_grading_language_restriction__access() {
        String problemJid = createProblem(ADMIN, "problem").getJid();

        assertAccess(
                token -> gradingClient.getGradingLanguageRestriction(token, problemJid),
                token -> gradingClient.updateGradingLanguageRestriction(
                        token, problemJid, LanguageRestriction.noRestriction()))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);
    }

    private static ProblemGradingEngineUpdateData engineData(String engine) {
        return new ProblemGradingEngineUpdateData.Builder().engine(engine).build();
    }
}

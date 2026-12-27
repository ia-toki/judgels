package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import judgels.api.catalog.CatalogVersion;
import judgels.api.catalog.problem.Problem;
import judgels.api.catalog.problem.ProblemStatement;
import judgels.api.catalog.problem.editorial.ProblemEditorial;
import judgels.api.catalog.problem.editorial.ProblemEditorialCreateData;
import judgels.api.catalog.problem.partner.ProblemPartnerData;
import judgels.api.submission.programming.Submission;
import judgels.api.training.problemset.ProblemSet;
import judgels.api.user.User;
import judgels.client.ProblemClient;
import judgels.client.ProblemEditorialClient;
import judgels.client.ProblemGradingClient;
import judgels.client.ProblemPartnerClient;
import judgels.client.ProblemStatementClient;
import judgels.client.ProblemSubmissionClient;
import judgels.client.ProblemVersionClient;
import judgels.client.TrainingSubmissionClient;
import judgels.grading.api.Verdict;
import org.junit.jupiter.api.Test;

/** Follows a problem from its writer to the users who solve it. */
class ProblemFlowIntegrationTests extends BaseTrainingApiIntegrationTests {
    private static final String WRITER = "writer";
    private static final String PARTNER = "partner";

    private final ProblemClient problemClient = createClient(ProblemClient.class);
    private final ProblemStatementClient statementClient = createClient(ProblemStatementClient.class);
    private final ProblemGradingClient gradingClient = createClient(ProblemGradingClient.class);
    private final ProblemEditorialClient editorialClient = createClient(ProblemEditorialClient.class);
    private final ProblemPartnerClient partnerClient = createClient(ProblemPartnerClient.class);
    private final ProblemVersionClient versionClient = createClient(ProblemVersionClient.class);
    private final ProblemSubmissionClient problemSubmissionClient = createClient(ProblemSubmissionClient.class);
    private final TrainingSubmissionClient trainingSubmissionClient = createClient(TrainingSubmissionClient.class);

    @Test
    void write_and_publish_problem() throws Exception {
        User writer = createUser(WRITER);
        grantProblemWriter(writer);
        String writerToken = getToken(writer);

        // The writer creates a problem, with an image in its statement, and test data.

        Problem problem = createProblem(WRITER, "shortest-path");
        String problemJid = problem.getJid();
        statementClient.uploadStatementMediaFile(writerToken, problemJid, file("graph.png", "GRAPH"));
        statementClient.updateStatement(writerToken, problemJid, "en-US", new ProblemStatement.Builder()
                .title("Shortest Path")
                .text("<p>Find the path.</p><img src=\"render/graph.png\">")
                .build());

        gradingClient.uploadGradingTestDataZip(writerToken, problemJid, zipFile("testdata.zip", Map.of(
                "sample_1.in", "1",
                "sample_1.out", "1",
                "1.in", "2",
                "1.out", "2")));
        gradingClient.updateGradingConfig(
                writerToken,
                problemJid,
                gradingClient.autoPopulateGradingConfig(writerToken, problemJid));

        // The work can be tried out only once it is committed.

        assertForbidden(() -> problemSubmissionClient.createSubmission(
                writerToken, problemJid, "Cpp11", sourceFile("ac.cpp")));
        commitProblem(WRITER, problem, "Write problem");

        Submission trial = problemSubmissionClient.createSubmission(
                writerToken, problemJid, "Cpp11", sourceFile("ac.cpp"));
        await().untilAsserted(() -> assertThat(problemSubmissionClient
                .getSubmissionWithSourceById(writerToken, problemJid, trial.getId())
                .getData().getSubmission().getLatestGrading().get().getVerdict())
                .isEqualTo(Verdict.ACCEPTED));

        // A partner helps out by writing the editorial.

        User partner = createUser(PARTNER);
        grantProblemWriter(partner);
        String partnerToken = getToken(partner);
        assertForbidden(() -> problemClient.getProblem(partnerToken, problemJid));

        partnerClient.setPartners(writerToken, problemJid, List.of(
                new ProblemPartnerData.Builder().username(PARTNER).build()));
        editorialClient.createEditorial(partnerToken, problemJid, new ProblemEditorialCreateData.Builder()
                .initialLanguage("en-US")
                .build());
        editorialClient.updateEditorial(partnerToken, problemJid, "en-US", new ProblemEditorial.Builder()
                .text("<p>Use Dijkstra.</p>")
                .build());
        assertThat(editorialClient.hasEditorial(writerToken, problemJid)).isFalse();
        commitProblem(PARTNER, problem, "Write editorial");
        assertThat(editorialClient.hasEditorial(writerToken, problemJid)).isTrue();
        assertThat(versionClient.getVersions(writerToken, problemJid).getData())
                .extracting(CatalogVersion::getUserJid)
                .containsExactly(partner.getJid(), writer.getJid(), writer.getJid());

        // The admin publishes it in a problem set, where users read the statement, image included, and solve it.

        ProblemSet problemSet = createProblemSet(createArchive("archive"), "problem-set");
        problemSetProblemClient.setProblems(adminToken, problemSet.getJid(), List.of(
                problemSetProblemData("A", "shortest-path")));

        var statement = problemSetProblemClient.getProblemWorksheet(userAToken, problemSet.getJid(), "A")
                .getWorksheet()
                .getStatement();
        assertThat(statement.getTitle()).isEqualTo("Shortest Path");

        Matcher imageUrl = Pattern.compile("<img src=\"([^\"]+)\">").matcher(statement.getText());
        assertThat(imageUrl.find()).isTrue();
        assertThat(fetch(imageUrl.group(1)).body()).isEqualTo("GRAPH");

        Submission submission = trainingSubmissionClient.createSubmission(
                userAToken, problemSet.getJid(), problemJid, "Cpp11", sourceFile("ac.cpp"));
        await().untilAsserted(() -> assertThat(trainingSubmissionClient
                .getSubmission(userAToken, submission.getJid())
                .getLatestGrading().get().getVerdict())
                .isEqualTo(Verdict.ACCEPTED));
        assertThat(problemSetProblemClient.getProblemEditorial(userAToken, problemSet.getJid(), "A")
                .getEditorial().getText())
                .isEqualTo("<p>Use Dijkstra.</p>");
    }
}

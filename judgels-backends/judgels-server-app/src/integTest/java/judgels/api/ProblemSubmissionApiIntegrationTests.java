package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import judgels.api.catalog.problem.Problem;
import judgels.api.catalog.problem.ProblemStatement;
import judgels.api.catalog.problem.partner.ProblemPartnerData;
import judgels.api.submission.programming.Grading;
import judgels.api.submission.programming.Submission;
import judgels.api.user.User;
import judgels.client.ProblemClient;
import judgels.client.ProblemPartnerClient;
import judgels.client.ProblemStatementClient;
import judgels.client.ProblemSubmissionClient;
import judgels.client.ProblemVersionClient;
import judgels.grading.api.Verdict;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ProblemSubmissionApiIntegrationTests extends BaseCatalogApiIntegrationTests {
    private static final String PARTNER = "partner";

    private final ProblemClient problemClient = createClient(ProblemClient.class);
    private final ProblemPartnerClient partnerClient = createClient(ProblemPartnerClient.class);
    private final ProblemStatementClient statementClient = createClient(ProblemStatementClient.class);
    private final ProblemSubmissionClient submissionClient = createClient(ProblemSubmissionClient.class);
    private final ProblemVersionClient versionClient = createClient(ProblemVersionClient.class);

    @BeforeAll
    static void beforeAll() {
        User partner = createUser(PARTNER);
        grantProblemWriter(partner);
        getToken(partner);
    }

    @Test
    void create_get_regrade_submission() {
        String problemJid = createProblemWithPartner("problem").getJid();

        assertThat(submissionClient.getSubmissionConfig(adminToken, problemJid).getSourceKeys())
                .containsOnlyKeys("source");
        assertThat(problemClient.getProblemPermissions(tokenOf(PARTNER), problemJid).getReasonNotAllowedToSubmit())
                .isEmpty();

        Submission submission = submit(ADMIN, problemJid, "wa-40.cpp");
        assertThat(submission.getUserJid()).isEqualTo(admin.getJid());
        assertThat(submission.getProblemJid()).isEqualTo(problemJid);
        assertThat(submission.getContainerJid()).isEqualTo(problemJid);
        assertThat(submission.getGradingLanguage()).isEqualTo("Cpp11");

        Grading grading = awaitGrading(problemJid, submission);
        assertThat(grading.getVerdict()).isEqualTo(Verdict.WRONG_ANSWER);
        assertThat(grading.getScore()).isEqualTo(40);

        var response = submissionClient.getSubmissions(tokenOf(PARTNER), problemJid);
        assertThat(response.getData().getPage()).extracting(Submission::getJid).containsExactly(submission.getJid());
        assertThat(response.getProfilesMap()).containsOnlyKeys(admin.getJid());

        var sourceResponse =
                submissionClient.getSubmissionWithSourceById(tokenOf(PARTNER), problemJid, submission.getId());
        assertThat(sourceResponse.getData().getSubmission().getJid()).isEqualTo(submission.getJid());
        assertThat(sourceResponse.getData().getSource().get().getSubmissionFiles().get("source").getName())
                .isEqualTo("wa-40.cpp");
        assertThat(sourceResponse.getProfile().getUsername()).isEqualTo(ADMIN);

        submissionClient.regradeSubmission(adminToken, problemJid, submission.getJid());
        Grading regrading = awaitGrading(problemJid, submission);
        assertThat(regrading.getJid()).isNotEqualTo(grading.getJid());

        submissionClient.regradeSubmissions(adminToken, problemJid);
        assertThat(awaitGrading(problemJid, submission).getJid()).isNotEqualTo(regrading.getJid());
    }

    @Test
    void create_get_regrade_submission__not_found() {
        String problemJid = createProblem(ADMIN, "problem").getJid();
        String otherProblemJid = createProblem(ADMIN, "other-problem").getJid();
        Submission otherSubmission = submit(ADMIN, otherProblemJid, "ac.cpp");

        assertThat(submissionClient.getSubmissions(adminToken, problemJid).getData().getPage()).isEmpty();
        assertNotFound(() -> submissionClient
                .getSubmissionWithSourceById(adminToken, problemJid, otherSubmission.getId()))
                .hasMessageContaining("Submission '" + otherSubmission.getId() + "' not found.");
        assertNotFound(() -> submissionClient.regradeSubmission(adminToken, problemJid, otherSubmission.getJid()))
                .hasMessageContaining("Submission '" + otherSubmission.getJid() + "' not found.");

        String bundleProblemJid = createBundleProblem(ADMIN, "bundle-problem").getJid();
        assertNotFound(() -> submissionClient.getSubmissions(adminToken, bundleProblemJid))
                .hasMessageContaining("The problem is not a programming problem.");
        assertNotFound(() -> submissionClient.getSubmissionConfig(adminToken, bundleProblemJid))
                .hasMessageContaining("The problem is not a programming problem.");
        assertNotFound(() -> submit(ADMIN, bundleProblemJid, "ac.cpp"))
                .hasMessageContaining("The problem is not a programming problem.");
        assertNotFound(() -> submissionClient.regradeSubmissions(adminToken, bundleProblemJid))
                .hasMessageContaining("The problem is not a programming problem.");
    }

    @Test
    void create_submission__forbidden() {
        String problemJid = createProblem(ADMIN, "problem").getJid();
        Submission submission = submit(ADMIN, problemJid, "ac.cpp");

        statementClient.updateStatement(adminToken, problemJid, "en-US", new ProblemStatement.Builder()
                .title("Title")
                .text("Text")
                .build());

        // A submission is graded against the committed version, so the actor's local changes would be left out.
        assertThat(problemClient.getProblemPermissions(adminToken, problemJid).getReasonNotAllowedToSubmit())
                .isPresent();
        assertForbidden(() -> submit(ADMIN, problemJid, "ac.cpp"))
                .hasMessageContaining("Submission not allowed if there are local changes.");

        assertPermitted(() -> submit("superadmin", problemJid, "ac.cpp"));
        assertPermitted(() -> submissionClient.regradeSubmission(adminToken, problemJid, submission.getJid()));
        assertPermitted(() -> submissionClient.regradeSubmissions(adminToken, problemJid));

        versionClient.discardVersionLocalChanges(adminToken, problemJid);

        assertPermitted(() -> submit(ADMIN, problemJid, "ac.cpp"));
    }

    @Test
    void create_get_regrade_submission__access() {
        String problemJid = createProblemWithPartner("problem").getJid();
        Submission submission = submit(ADMIN, problemJid, "ac.cpp");

        assertAccess(
                token -> submissionClient.createSubmission(token, problemJid, "Cpp11", sourceFile("ac.cpp")),
                token -> submissionClient.getSubmissionConfig(token, problemJid),
                token -> submissionClient.getSubmissions(token, problemJid),
                token -> submissionClient.getSubmissionWithSourceById(token, problemJid, submission.getId()),
                token -> submissionClient.regradeSubmission(token, problemJid, submission.getJid()),
                token -> submissionClient.regradeSubmissions(token, problemJid))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN, PARTNER);
    }

    private Problem createProblemWithPartner(String slug) {
        Problem problem = createProblem(ADMIN, slug);
        partnerClient.setPartners(adminToken, problem.getJid(), List.of(
                new ProblemPartnerData.Builder().username(PARTNER).build()));
        return problem;
    }

    private Submission submit(String username, String problemJid, String filename) {
        return submissionClient.createSubmission(tokenOf(username), problemJid, "Cpp11", sourceFile(filename));
    }

    private Grading awaitGrading(String problemJid, Submission submission) {
        return awaitResult(
                () -> submissionClient.getSubmissionWithSourceById(adminToken, problemJid, submission.getId())
                        .getData().getSubmission().getLatestGrading().get(),
                grading -> grading.getVerdict() != Verdict.PENDING);
    }
}

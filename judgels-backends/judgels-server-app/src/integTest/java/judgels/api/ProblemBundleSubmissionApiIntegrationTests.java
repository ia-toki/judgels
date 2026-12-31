package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import judgels.api.catalog.problem.Problem;
import judgels.api.catalog.problem.bundle.ItemType;
import judgels.api.catalog.problem.partner.ProblemPartnerData;
import judgels.api.submission.bundle.BundleAnswer;
import judgels.api.submission.bundle.BundleSubmission;
import judgels.api.user.User;
import judgels.client.ProblemBundleSubmissionClient;
import judgels.client.ProblemItemClient;
import judgels.client.ProblemPartnerClient;
import judgels.client.ProblemVersionClient;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ProblemBundleSubmissionApiIntegrationTests extends BaseCatalogApiIntegrationTests {
    private static final String PARTNER = "partner";

    private final ProblemPartnerClient partnerClient = createClient(ProblemPartnerClient.class);
    private final ProblemItemClient itemClient = createClient(ProblemItemClient.class);
    private final ProblemBundleSubmissionClient submissionClient = createClient(ProblemBundleSubmissionClient.class);
    private final ProblemVersionClient versionClient = createClient(ProblemVersionClient.class);

    @BeforeAll
    static void beforeAll() {
        User partner = createUser(PARTNER);
        grantProblemWriter(partner);
        getToken(partner);
    }

    @Test
    void create_get_regrade_bundle_submission() {
        Problem problem = createBundleProblemWithPartner("problem");
        String problemJid = problem.getJid();

        String choiceItemJid = createChoiceItem(problem);
        String essayItemJid = createBundleProblemItem(ADMIN, problem, ItemType.ESSAY, "2",
                essayConfig(10));
        commitProblem(ADMIN, problem, "Add items");

        submissionClient.createBundleSubmission(adminToken, problemJid, answer(Map.of(choiceItemJid, "b")));
        submissionClient.createBundleSubmission(adminToken, problemJid, answer(Map.of(
                choiceItemJid, "a",
                essayItemJid, "")));

        var response = submissionClient.getBundleSubmissions(tokenOf(PARTNER), problemJid);
        List<BundleSubmission> submissions = response.getData().getPage();
        assertThat(submissions).hasSize(2);
        assertThat(submissions).extracting(BundleSubmission::getAuthorJid).containsOnly(admin.getJid());
        assertThat(submissions).extracting(s -> s.getLatestGrading().getScore()).containsExactly(4.0, -1.0);
        assertThat(response.getProfilesMap()).containsOnlyKeys(admin.getJid());

        BundleSubmission submission = submissions.get(0);

        var answerResponse =
                submissionClient.getBundleSubmissionWithAnswerById(tokenOf(PARTNER), problemJid, submission.getId());
        assertThat(answerResponse.getData().getJid()).isEqualTo(submission.getJid());
        // The essay was left empty, so it was not answered.
        assertThat(answerResponse.getAnswer().getAnswers()).isEqualTo(Map.of(choiceItemJid, "a"));
        assertThat(answerResponse.getData().getLatestGrading().getDetails()).containsOnlyKeys(choiceItemJid);
        assertThat(answerResponse.getProfile().getUsername()).isEqualTo(admin.getUsername());

        submissionClient.regradeBundleSubmission(adminToken, problemJid, submission.getJid());
        submissionClient.regradeBundleSubmissions(adminToken, problemJid);

        assertThat(submissionClient.getBundleSubmissions(adminToken, problemJid).getData().getPage())
                .extracting(s -> s.getLatestGrading().getScore())
                .containsExactly(4.0, -1.0);
    }

    @Test
    void create_bundle_submission__bad_request() {
        Problem problem = createBundleProblem(ADMIN, "problem");
        String problemJid = problem.getJid();
        String choiceItemJid = createChoiceItem(problem);
        commitProblem(ADMIN, problem, "Add item");

        assertBadRequest(() -> submissionClient.createBundleSubmission(
                adminToken,
                problemJid,
                new BundleAnswer.Builder().answers(Map.of(choiceItemJid, "a")).languageCode("id-ID").build()))
                .hasMessageContaining("Language 'id-ID' is not enabled. Enabled: en-US.");
        assertThat(submissionClient.getBundleSubmissions(adminToken, problemJid).getData().getPage()).isEmpty();
    }

    @Test
    void create_get_regrade_bundle_submission__not_found() {
        Problem problem = createBundleProblem(ADMIN, "problem");
        String choiceItemJid = createChoiceItem(problem);
        commitProblem(ADMIN, problem, "Add item");
        BundleSubmission submission = createSubmission(problem, choiceItemJid);

        // A submission is reachable only through its own problem.
        String otherProblemJid = createBundleProblem(ADMIN, "other-problem").getJid();
        assertNotFound(() -> submissionClient
                .getBundleSubmissionWithAnswerById(adminToken, otherProblemJid, submission.getId()))
                .hasMessageContaining("Submission '" + submission.getId() + "' not found.");
        assertNotFound(() -> submissionClient
                .regradeBundleSubmission(adminToken, otherProblemJid, submission.getJid()))
                .hasMessageContaining("Submission '" + submission.getJid() + "' not found.");

        String programmingProblemJid = createProblem(ADMIN, "programming-problem").getJid();
        assertNotFound(() -> submissionClient.getBundleSubmissions(adminToken, programmingProblemJid))
                .hasMessageContaining("The problem is not a bundle problem.");
        assertNotFound(() -> submissionClient
                .createBundleSubmission(adminToken, programmingProblemJid, answer(Map.of())))
                .hasMessageContaining("The problem is not a bundle problem.");
        assertNotFound(() -> submissionClient.regradeBundleSubmissions(adminToken, programmingProblemJid))
                .hasMessageContaining("The problem is not a bundle problem.");
    }

    @Test
    void create_bundle_submission__forbidden() {
        Problem problem = createBundleProblem(ADMIN, "problem");
        String problemJid = problem.getJid();
        String choiceItemJid = createChoiceItem(problem);
        commitProblem(ADMIN, problem, "Add item");

        // A submission is graded against the committed version, so the actor's local changes would be left out.
        itemClient.moveItemDown(adminToken, problemJid, choiceItemJid);

        assertForbidden(() -> submissionClient
                .createBundleSubmission(adminToken, problemJid, answer(Map.of(choiceItemJid, "a"))))
                .hasMessageContaining("Submission not allowed if there are local changes.");
        assertPermitted(() -> submissionClient.regradeBundleSubmissions(adminToken, problemJid));

        versionClient.discardVersionLocalChanges(adminToken, problemJid);

        assertPermitted(() -> submissionClient
                .createBundleSubmission(adminToken, problemJid, answer(Map.of(choiceItemJid, "a"))));
    }

    @Test
    void create_get_regrade_bundle_submission__access() {
        Problem problem = createBundleProblemWithPartner("problem");
        String problemJid = problem.getJid();
        String choiceItemJid = createChoiceItem(problem);
        commitProblem(ADMIN, problem, "Add item");
        BundleSubmission submission = createSubmission(problem, choiceItemJid);

        assertAccess(
                token -> submissionClient.createBundleSubmission(
                        token, problemJid, answer(Map.of(choiceItemJid, "a"))),
                token -> submissionClient.getBundleSubmissions(token, problemJid),
                token -> submissionClient.getBundleSubmissionWithAnswerById(token, problemJid, submission.getId()),
                token -> submissionClient.regradeBundleSubmission(token, problemJid, submission.getJid()),
                token -> submissionClient.regradeBundleSubmissions(token, problemJid))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN, PARTNER);
    }

    private Problem createBundleProblemWithPartner(String slug) {
        Problem problem = createBundleProblem(ADMIN, slug);
        partnerClient.setPartners(adminToken, problem.getJid(), List.of(
                new ProblemPartnerData.Builder().username(PARTNER).build()));
        return problem;
    }

    private static String createChoiceItem(Problem problem) {
        return createBundleProblemItem(ADMIN, problem, ItemType.MULTIPLE_CHOICE, "1",
                multipleChoiceConfig(4, -1, "a"));
    }

    private BundleSubmission createSubmission(Problem problem, String choiceItemJid) {
        submissionClient.createBundleSubmission(adminToken, problem.getJid(), answer(Map.of(choiceItemJid, "a")));
        return submissionClient.getBundleSubmissions(adminToken, problem.getJid()).getData().getPage().get(0);
    }

    private static BundleAnswer answer(Map<String, String> answers) {
        return new BundleAnswer.Builder()
                .answers(answers)
                .languageCode("en-US")
                .build();
    }
}

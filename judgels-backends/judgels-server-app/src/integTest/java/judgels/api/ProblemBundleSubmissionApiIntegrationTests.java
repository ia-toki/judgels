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
import org.junit.jupiter.api.Test;

class ProblemBundleSubmissionApiIntegrationTests extends BaseCatalogApiIntegrationTests {
    private final ProblemPartnerClient partnerClient = createClient(ProblemPartnerClient.class);
    private final ProblemItemClient itemClient = createClient(ProblemItemClient.class);
    private final ProblemBundleSubmissionClient submissionClient = createClient(ProblemBundleSubmissionClient.class);
    private final ProblemVersionClient versionClient = createClient(ProblemVersionClient.class);

    @Test
    void submit_get_regrade_submission() {
        User partner = createUser("partner");
        grantProblemWriter(partner);
        String partnerToken = getToken(partner);

        Problem problem = createBundleProblem(ADMIN, "problem");
        String problemJid = problem.getJid();

        partnerClient.setPartners(adminToken, problemJid, List.of(new ProblemPartnerData.Builder()
                .username(partner.getUsername())
                .build()));

        String choiceItemJid = createBundleProblemItem(ADMIN, problem, ItemType.MULTIPLE_CHOICE, "1",
                multipleChoiceConfig(4, -1, "a"));
        String essayItemJid = createBundleProblemItem(ADMIN, problem, ItemType.ESSAY, "2",
                essayConfig(10));

        submissionClient.createBundleSubmission(adminToken, problemJid, answer(Map.of(choiceItemJid, "b")));
        submissionClient.createBundleSubmission(adminToken, problemJid, answer(Map.of(
                choiceItemJid, "a",
                essayItemJid, "")));

        assertBadRequest(() -> submissionClient.createBundleSubmission(
                adminToken,
                problemJid,
                new BundleAnswer.Builder().answers(Map.of(choiceItemJid, "a")).languageCode("id-ID").build()));

        var response = submissionClient.getBundleSubmissions(partnerToken, problemJid);
        List<BundleSubmission> submissions = response.getData().getPage();
        assertThat(submissions).hasSize(2);
        assertThat(submissions).extracting(BundleSubmission::getAuthorJid).containsOnly(admin.getJid());
        assertThat(submissions).extracting(s -> s.getLatestGrading().getScore()).containsExactly(4.0, -1.0);
        assertThat(response.getProfilesMap()).containsOnlyKeys(admin.getJid());

        BundleSubmission submission = submissions.get(0);

        var answerResponse =
                submissionClient.getBundleSubmissionWithAnswerById(partnerToken, problemJid, submission.getId());
        assertThat(answerResponse.getData().getJid()).isEqualTo(submission.getJid());
        // The essay was left empty, so it was not answered.
        assertThat(answerResponse.getAnswer().getAnswers()).isEqualTo(Map.of(choiceItemJid, "a"));
        assertThat(answerResponse.getData().getLatestGrading().getDetails()).containsOnlyKeys(choiceItemJid);
        assertThat(answerResponse.getProfile().getUsername()).isEqualTo(admin.getUsername());

        // A submission is reachable only through its own problem.
        String otherProblemJid = createBundleProblem(ADMIN, "other-problem").getJid();
        assertNotFound(() -> submissionClient
                .getBundleSubmissionWithAnswerById(adminToken, otherProblemJid, submission.getId()));
        assertNotFound(() -> submissionClient
                .regradeBundleSubmission(adminToken, otherProblemJid, submission.getJid()));

        assertPermitted(() -> submissionClient.regradeBundleSubmission(adminToken, problemJid, submission.getJid()));
        assertPermitted(() -> submissionClient.regradeBundleSubmissions(adminToken, problemJid));

        assertThat(submissionClient.getBundleSubmissions(adminToken, problemJid).getData().getPage())
                .extracting(s -> s.getLatestGrading().getScore())
                .containsExactly(4.0, -1.0);

        assertPermitted(() -> submissionClient
                .createBundleSubmission(partnerToken, problemJid, answer(Map.of(choiceItemJid, "a"))));
        assertPermitted(() -> submissionClient.regradeBundleSubmission(partnerToken, problemJid, submission.getJid()));
        assertPermitted(() -> submissionClient.regradeBundleSubmissions(partnerToken, problemJid));

        assertForbidden(() -> submissionClient.getBundleSubmissions(userToken, problemJid));
        assertForbidden(() -> submissionClient
                .getBundleSubmissionWithAnswerById(userToken, problemJid, submission.getId()));

        // A submission is graded against the committed version, so the actor's local changes would be left out.
        itemClient.moveItemDown(adminToken, problemJid, choiceItemJid);

        assertForbidden(() -> submissionClient
                .createBundleSubmission(adminToken, problemJid, answer(Map.of(choiceItemJid, "a"))));
        assertPermitted(() -> submissionClient.regradeBundleSubmissions(adminToken, problemJid));

        versionClient.discardVersionLocalChanges(adminToken, problemJid);

        assertPermitted(() -> submissionClient
                .createBundleSubmission(adminToken, problemJid, answer(Map.of(choiceItemJid, "a"))));
    }

    @Test
    void submit__programming_problem() {
        String problemJid = createProblem(ADMIN, "programming-problem").getJid();

        assertNotFound(() -> submissionClient.getBundleSubmissions(adminToken, problemJid));
        assertNotFound(() -> submissionClient.createBundleSubmission(adminToken, problemJid, answer(Map.of())));
        assertNotFound(() -> submissionClient.regradeBundleSubmissions(adminToken, problemJid));
    }

    private static BundleAnswer answer(Map<String, String> answers) {
        return new BundleAnswer.Builder()
                .answers(answers)
                .languageCode("en-US")
                .build();
    }
}

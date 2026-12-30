package judgels.api;

import static judgels.api.catalog.problem.ProblemType.BUNDLE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.util.List;
import java.util.Map;
import judgels.api.catalog.problem.Problem;
import judgels.api.catalog.problem.bundle.ItemType;
import judgels.api.catalog.problem.bundle.StatementItemConfig;
import judgels.api.catalog.problem.bundle.item.ProblemItemUpdateData;
import judgels.api.submission.bundle.ItemSubmission;
import judgels.api.submission.bundle.ItemSubmissionData;
import judgels.api.submission.bundle.ItemVerdict;
import judgels.api.training.problemset.ProblemSet;
import judgels.api.training.problemset.problem.ProblemSetProblemData;
import judgels.api.training.submission.bundle.TrainingSubmissionSummaryResponse;
import judgels.client.ProblemItemClient;
import judgels.client.TrainingItemSubmissionClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TrainingItemSubmissionApiIntegrationTests extends BaseTrainingApiIntegrationTests {
    private final TrainingItemSubmissionClient submissionClient = createClient(TrainingItemSubmissionClient.class);

    private ProblemSet problemSet;

    private Problem problem;
    private String statementJid;
    private String choiceJid;
    private String shortAnswerJid;

    @BeforeEach
    void before() {
        problem = createBundleProblem(ADMIN, randomString());
        updateProblemStatement(ADMIN, problem, "Quiz", "text");
        statementJid = createBundleProblemItem(
                ADMIN, problem, ItemType.STATEMENT, "1-2", new StatementItemConfig.Builder().statement("text").build());
        choiceJid = createBundleProblemItem(
                ADMIN, problem, ItemType.MULTIPLE_CHOICE, "1", multipleChoiceConfig(4, -1, "a"));
        shortAnswerJid = createBundleProblemItem(
                ADMIN, problem, ItemType.SHORT_ANSWER, "2", shortAnswerConfig(4, -1, "123"));

        problemSet = createProblemSet(createArchive("archive"), "problem-set");
        problemSetProblemClient.setProblems(adminToken, problemSet.getJid(), List.of(
                problemSetProblemData("A", PROBLEM_1_SLUG),
                new ProblemSetProblemData.Builder().alias("C").slug(problem.getSlug()).type(BUNDLE).build()));
    }

    @Test
    void answer_get_summary_clear_answer() {
        submit(USER_A, choiceJid, "a");

        Map<String, ItemSubmission> answersMap = getLatestAnswers(USER_A, null);
        assertThat(answersMap).containsOnlyKeys(choiceJid);
        assertThat(answersMap.get(choiceJid).getAnswer()).isEqualTo("a");
        assertThat(answersMap.get(choiceJid).getGrading()).isEmpty();

        var summary = getSummary(USER_A, null);
        assertThat(summary.getProfile().getUsername()).isEqualTo(USER_A);
        assertThat(summary.getProblemAliasesMap())
                .isEqualTo(Map.of(problemSet.getJid() + "-" + problem.getJid(), "C"));
        assertThat(summary.getProblemNamesMap()).isEqualTo(Map.of(problem.getJid(), "Quiz"));
        assertThat(summary.getItemJidsByProblemJid())
                .isEqualTo(Map.of(problem.getJid(), List.of(choiceJid, shortAnswerJid)));
        assertThat(summary.getItemTypesMap())
                .isEqualTo(Map.of(choiceJid, ItemType.MULTIPLE_CHOICE, shortAnswerJid, ItemType.SHORT_ANSWER));
        assertThat(summary.getSubmissionsByItemJid()).containsOnlyKeys(choiceJid);
        assertThat(summary.getConfig().getCanManage()).isFalse();

        assertThat(submissionClient.getItemSubmissionSummary(userAToken, problemSet.getJid(), null)).isEqualTo(summary);

        submit(USER_A, choiceJid, "");
        assertThat(getLatestAnswers(USER_A, null)).isEmpty();
        assertThat(getSummary(USER_A, null).getSubmissionsByItemJid()).isEmpty();

        assertNotFound(() -> submit(USER_A, "bogus", choiceJid, "a"));
        assertBadRequest(() -> submit(USER_A, "A", choiceJid, "a"))
                .hasMessageContaining("The type of the problem is PROGRAMMING");
        assertBadRequest(() -> submit(USER_A, statementJid, "a"))
                .hasMessageContaining("An item of type STATEMENT cannot be answered.");

        var params = new TrainingItemSubmissionClient.GetItemSubmissionSummaryParams();
        params.problemAlias = "bogus";
        assertNotFound(() -> submissionClient.getItemSubmissionSummary(userAToken, problemSet.getJid(), params));
    }

    @Test
    void get_submissions() {
        submit(USER_A, choiceJid, "a");
        submit(USER_A, shortAnswerJid, "42");

        var response = submissionClient.getItemSubmissions(userAToken, problemSet.getJid(), null);
        assertThat(response.getData().getPage())
                .extracting(
                        ItemSubmission::getUserJid,
                        ItemSubmission::getItemJid,
                        ItemSubmission::getAnswer,
                        submission -> submission.getGrading().get().getVerdict())
                .containsExactly(
                        tuple(userA.getJid(), shortAnswerJid, "42", ItemVerdict.WRONG_ANSWER),
                        tuple(userA.getJid(), choiceJid, "a", ItemVerdict.ACCEPTED));
        assertThat(response.getProfilesMap()).containsOnlyKeys(userA.getJid());
        assertThat(response.getProblemAliasesMap())
                .isEqualTo(Map.of(problemSet.getJid() + "-" + problem.getJid(), "C"));
        assertThat(response.getItemNumbersMap()).isEqualTo(Map.of(choiceJid, 1, shortAnswerJid, 2));
        assertThat(response.getItemTypesMap())
                .isEqualTo(Map.of(choiceJid, ItemType.MULTIPLE_CHOICE, shortAnswerJid, ItemType.SHORT_ANSWER));
        assertThat(response.getConfig().getCanManage()).isFalse();

        for (String username : List.of(ADMIN, USER_B, GUEST)) {
            assertThat(submissionClient.getItemSubmissions(tokenOf(username), problemSet.getJid(), null).getData())
                    .as(username)
                    .isEqualTo(response.getData());
        }

        var params = new TrainingItemSubmissionClient.GetItemSubmissionsParams();
        params.username = USER_B;
        response = submissionClient.getItemSubmissions(adminToken, problemSet.getJid(), params);
        assertThat(response.getData().getPage()).isEmpty();
        assertThat(response.getConfig().getCanManage()).isTrue();

        assertNotFound(() -> submissionClient.getItemSubmissions(userAToken, "bogus", null));
    }

    @Test
    void get_answers__of_others() {
        submit(USER_A, choiceJid, "a");

        assertThat(getLatestAnswers(ADMIN, USER_A)).containsOnlyKeys(choiceJid);
        assertThat(getSummary(ADMIN, USER_A).getProfile().getUsername()).isEqualTo(USER_A);
        assertThat(getSummary(ADMIN, USER_A).getConfig().getCanManage()).isTrue();

        assertThat(getLatestAnswers(USER_A, USER_A)).containsOnlyKeys(choiceJid);
        assertThat(getSummary(USER_A, USER_A).getProfile().getUsername()).isEqualTo(USER_A);

        assertForbidden(() -> getLatestAnswers(USER_B, USER_A));
        assertForbidden(() -> getLatestAnswers(GUEST, USER_A));
        assertForbidden(() -> getSummary(USER_B, USER_A));
        assertNotFound(() -> getSummary(USER_B, "bogus")).hasMessageContaining("User 'bogus' not found.");
    }

    @Test
    void regrade_submissions__with_filters() {
        submit(USER_A, choiceJid, "b");
        submit(USER_B, choiceJid, "b");

        // The answer key turns out to be wrong.
        createClient(ProblemItemClient.class).updateItem(
                adminToken, problem.getJid(), choiceJid, "en-US", new ProblemItemUpdateData.Builder()
                        .type(ItemType.MULTIPLE_CHOICE)
                        .meta("1")
                        .config(multipleChoiceConfig(4, -1, "b"))
                        .build());
        commitProblem(ADMIN, problem, "Fix answer key");

        assertBadRequest(() -> submissionClient.regradeItemSubmissions(
                adminToken, new TrainingItemSubmissionClient.RegradeItemSubmissionsParams()));

        assertNotFound(() -> regrade("bogus", "C"));
        assertNotFound(() -> regrade(USER_A, "bogus"));
        assertThat(getChoiceVerdict(USER_A)).isEqualTo(ItemVerdict.WRONG_ANSWER);

        regrade(USER_A, "C");
        assertThat(getChoiceVerdict(USER_A)).isEqualTo(ItemVerdict.ACCEPTED);
        assertThat(getChoiceVerdict(USER_B)).isEqualTo(ItemVerdict.WRONG_ANSWER);

        regrade(null, "C");
        assertThat(getChoiceVerdict(USER_B)).isEqualTo(ItemVerdict.ACCEPTED);
    }

    @Test
    void access() {
        submit(USER_A, choiceJid, "a");
        String submissionJid = getLatestAnswers(USER_A, null).get(choiceJid).getJid();

        var params = new TrainingItemSubmissionClient.RegradeItemSubmissionsParams();
        params.containerJid = problemSet.getJid();

        assertAccess(token -> submissionClient.getItemSubmissions(token, problemSet.getJid(), null))
                .permitted(ADMIN, USER_A, USER_B, GUEST);
        assertAccess(
                token -> submissionClient.regradeItemSubmission(token, submissionJid),
                token -> submissionClient.regradeItemSubmissions(token, params))
                .forbidden(USER_A, USER_B)
                .permitted(ADMIN);
    }

    private void submit(String username, String itemJid, String answer) {
        submit(username, "C", itemJid, answer);
    }

    private void submit(String username, String problemAlias, String itemJid, String answer) {
        submissionClient.createItemSubmission(tokenOf(username), new ItemSubmissionData.Builder()
                .containerJid(problemSet.getJid())
                .problemAlias(problemAlias)
                .itemJid(itemJid)
                .answer(answer)
                .build());
    }

    private void regrade(String username, String problemAlias) {
        var params = new TrainingItemSubmissionClient.RegradeItemSubmissionsParams();
        params.containerJid = problemSet.getJid();
        params.username = username;
        params.problemAlias = problemAlias;
        submissionClient.regradeItemSubmissions(adminToken, params);
    }

    private ItemVerdict getChoiceVerdict(String username) {
        return getSummary(username, null).getSubmissionsByItemJid().get(choiceJid).getGrading().get().getVerdict();
    }

    private Map<String, ItemSubmission> getLatestAnswers(String username, String filterUsername) {
        var params = new TrainingItemSubmissionClient.GetLatestItemSubmissionsParams();
        params.username = filterUsername;
        return submissionClient.getLatestItemSubmissions(tokenOf(username), problemSet.getJid(), "C", params);
    }

    private TrainingSubmissionSummaryResponse getSummary(String username, String filterUsername) {
        var params = new TrainingItemSubmissionClient.GetItemSubmissionSummaryParams();
        params.problemAlias = "C";
        params.username = filterUsername;
        return submissionClient.getItemSubmissionSummary(tokenOf(username), problemSet.getJid(), params);
    }
}

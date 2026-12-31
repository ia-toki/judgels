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
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TrainingItemSubmissionApiIntegrationTests extends BaseTrainingApiIntegrationTests {
    private final TrainingItemSubmissionClient submissionClient = createClient(TrainingItemSubmissionClient.class);

    private static Problem problem;
    private static String statementJid;
    private static String choiceJid;
    private static String shortAnswerJid;

    private ProblemSet problemSet;

    // Creating a problem is slow, so the tests share one.
    @BeforeAll
    static void beforeAll() {
        problem = createBundleProblem(ADMIN, "quiz");
        updateProblemStatement(ADMIN, problem, "Quiz", "text");
        statementJid = createBundleProblemItem(
                ADMIN, problem, ItemType.STATEMENT, "1-2", new StatementItemConfig.Builder().statement("text").build());
        choiceJid = createChoiceItem(problem);
        shortAnswerJid = createBundleProblemItem(
                ADMIN, problem, ItemType.SHORT_ANSWER, "2", shortAnswerConfig(4, -1, "123"));
        commitProblem(ADMIN, problem, "Add items");
    }

    @BeforeEach
    void before() {
        problemSet = createProblemSet(createArchive("archive"), "problem-set");
        setProblemC(problem);
    }

    @Test
    void create_submission_get_summary() {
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
    }

    @Test
    void get_latest_submissions_summary__with_username_filter() {
        submit(USER_A, choiceJid, "a");

        assertThat(getLatestAnswers(ADMIN, USER_A)).containsOnlyKeys(choiceJid);
        assertThat(getSummary(ADMIN, USER_A).getProfile().getUsername()).isEqualTo(USER_A);
        assertThat(getSummary(ADMIN, USER_A).getConfig().getCanManage()).isTrue();

        assertThat(getLatestAnswers(USER_A, USER_A)).containsOnlyKeys(choiceJid);
        assertThat(getSummary(USER_A, USER_A).getProfile().getUsername()).isEqualTo(USER_A);
    }

    @Test
    void regrade_submissions__with_filters() {
        Problem ownProblem = useOwnProblem();
        String itemJid = createChoiceItem(ownProblem);
        commitProblem(ADMIN, ownProblem, "Add item");

        submit(USER_A, itemJid, "b");
        submit(USER_B, itemJid, "b");

        fixAnswerKey(ownProblem, itemJid);

        regrade(USER_A, "C");
        assertThat(getVerdict(USER_A, itemJid)).isEqualTo(ItemVerdict.ACCEPTED);
        assertThat(getVerdict(USER_B, itemJid)).isEqualTo(ItemVerdict.WRONG_ANSWER);

        regrade(null, "C");
        assertThat(getVerdict(USER_B, itemJid)).isEqualTo(ItemVerdict.ACCEPTED);
    }

    @Test
    void create_submission__bad_request() {
        assertBadRequest(() -> submit(USER_A, "A", choiceJid, "a"))
                .hasMessageContaining("The type of the problem is PROGRAMMING");
        assertBadRequest(() -> submit(USER_A, statementJid, "a"))
                .hasMessageContaining("An item of type STATEMENT cannot be answered.");

        assertThat(getLatestAnswers(USER_A, null)).isEmpty();
    }

    @Test
    void create_submission__not_found() {
        assertNotFound(() -> submit(USER_A, "bogus", choiceJid, "a"))
                .hasMessageContaining("Problem 'bogus' not found.");
    }

    @Test
    void get_submissions__not_found() {
        assertNotFound(() -> submissionClient.getItemSubmissions(userAToken, "bogus", null))
                .hasMessageContaining("Chapter 'bogus' not found.");
    }

    @Test
    void get_submission_summary__not_found() {
        var params = new TrainingItemSubmissionClient.GetItemSubmissionSummaryParams();
        params.problemAlias = "bogus";
        assertNotFound(() -> submissionClient.getItemSubmissionSummary(userAToken, problemSet.getJid(), params))
                .hasMessageContaining("Problem 'bogus' not found.");

        assertNotFound(() -> getSummary(USER_B, "bogus")).hasMessageContaining("User 'bogus' not found.");
    }

    @Test
    void regrade_submissions__bad_request() {
        Problem ownProblem = useOwnProblem();
        String itemJid = createChoiceItem(ownProblem);
        commitProblem(ADMIN, ownProblem, "Add item");

        submit(USER_A, itemJid, "b");
        fixAnswerKey(ownProblem, itemJid);

        assertBadRequest(() -> submissionClient.regradeItemSubmissions(
                adminToken, new TrainingItemSubmissionClient.RegradeItemSubmissionsParams()))
                .hasMessageContaining("containerJid is required");

        assertThat(getVerdict(USER_A, itemJid)).isEqualTo(ItemVerdict.WRONG_ANSWER);
    }

    @Test
    void regrade_submissions__not_found() {
        Problem ownProblem = useOwnProblem();
        String itemJid = createChoiceItem(ownProblem);
        commitProblem(ADMIN, ownProblem, "Add item");

        submit(USER_A, itemJid, "b");
        fixAnswerKey(ownProblem, itemJid);

        assertNotFound(() -> regrade("bogus", "C")).hasMessageContaining("User 'bogus' not found.");
        assertNotFound(() -> regrade(USER_A, "bogus")).hasMessageContaining("Problem 'bogus' not found.");

        assertThat(getVerdict(USER_A, itemJid)).isEqualTo(ItemVerdict.WRONG_ANSWER);
    }

    @Test
    void get_submissions__access() {
        assertAccess(token -> submissionClient.getItemSubmissions(token, problemSet.getJid(), null))
                .permitted(ADMIN, USER_A, USER_B, GUEST);
    }

    @Test
    void get_latest_submissions__access() {
        var params = new TrainingItemSubmissionClient.GetLatestItemSubmissionsParams();
        params.username = USER_A;

        assertAccess(token -> submissionClient.getLatestItemSubmissions(token, problemSet.getJid(), "C", params))
                .forbidden(USER_B, GUEST)
                .permitted(ADMIN, USER_A);
    }

    @Test
    void get_submission_summary__access() {
        var params = new TrainingItemSubmissionClient.GetItemSubmissionSummaryParams();
        params.username = USER_A;

        assertAccess(token -> submissionClient.getItemSubmissionSummary(token, problemSet.getJid(), params))
                .unauthorized(GUEST)
                .forbidden(USER_B)
                .permitted(ADMIN, USER_A);
    }

    @Test
    void regrade_submissions__access() {
        submit(USER_A, choiceJid, "a");
        String submissionJid = getLatestAnswers(USER_A, null).get(choiceJid).getJid();

        var params = new TrainingItemSubmissionClient.RegradeItemSubmissionsParams();
        params.containerJid = problemSet.getJid();

        assertAccess(
                token -> submissionClient.regradeItemSubmission(token, submissionJid),
                token -> submissionClient.regradeItemSubmissions(token, params))
                .unauthorized(GUEST)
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

    private void setProblemC(Problem problem) {
        problemSetProblemClient.setProblems(adminToken, problemSet.getJid(), List.of(
                problemSetProblemData("A", PROBLEM_1_SLUG),
                new ProblemSetProblemData.Builder().alias("C").slug(problem.getSlug()).type(BUNDLE).build()));
    }

    /** Replaces problem C with a new one, for a test that changes the answer key. */
    private Problem useOwnProblem() {
        Problem ownProblem = createBundleProblem(ADMIN, randomString());
        setProblemC(ownProblem);
        return ownProblem;
    }

    private static String createChoiceItem(Problem problem) {
        return createBundleProblemItem(
                ADMIN, problem, ItemType.MULTIPLE_CHOICE, "1", multipleChoiceConfig(4, -1, "a"));
    }

    private static void fixAnswerKey(Problem problem, String itemJid) {
        createClient(ProblemItemClient.class).updateItem(
                adminToken, problem.getJid(), itemJid, "en-US", new ProblemItemUpdateData.Builder()
                        .type(ItemType.MULTIPLE_CHOICE)
                        .meta("1")
                        .config(multipleChoiceConfig(4, -1, "b"))
                        .build());
        commitProblem(ADMIN, problem, "Fix answer key");
    }

    private void regrade(String username, String problemAlias) {
        var params = new TrainingItemSubmissionClient.RegradeItemSubmissionsParams();
        params.containerJid = problemSet.getJid();
        params.username = username;
        params.problemAlias = problemAlias;
        submissionClient.regradeItemSubmissions(adminToken, params);
    }

    private ItemVerdict getVerdict(String username, String itemJid) {
        return getSummary(username, null).getSubmissionsByItemJid().get(itemJid).getGrading().get().getVerdict();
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

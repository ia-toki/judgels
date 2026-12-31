package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import java.util.List;
import java.util.Map;
import judgels.api.catalog.problem.Problem;
import judgels.api.catalog.problem.bundle.ItemType;
import judgels.api.catalog.problem.bundle.MultipleChoiceItemConfig;
import judgels.api.catalog.problem.bundle.StatementItemConfig;
import judgels.api.catalog.problem.bundle.item.ProblemItemUpdateData;
import judgels.api.contest.Contest;
import judgels.api.contest.problem.ContestProblemData;
import judgels.api.contest.problem.ContestProblemStatus;
import judgels.api.contest.submission.bundle.ContestSubmissionSummaryResponse;
import judgels.api.submission.bundle.Grading;
import judgels.api.submission.bundle.ItemSubmission;
import judgels.api.submission.bundle.ItemSubmissionData;
import judgels.api.submission.bundle.ItemVerdict;
import judgels.client.ContestItemSubmissionClient;
import judgels.client.ProblemItemClient;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ContestItemSubmissionApiIntegrationTests extends BaseContestApiIntegrationTests {
    private final ContestItemSubmissionClient submissionClient = createClient(ContestItemSubmissionClient.class);

    private static Problem problem;
    private static String statementJid;
    private static String choice1Jid;
    private static String choice2Jid;
    private static String shortAnswerJid;
    private static String essayJid;

    private Contest contest;

    // Creating a problem is slow, so the tests share one.
    @BeforeAll
    static void beforeAll() {
        problem = createBundleProblem(MANAGER, "quiz");
        updateProblemStatement(MANAGER, problem, "Quiz", "text");

        statementJid = createBundleProblemItem(
                MANAGER, problem, ItemType.STATEMENT, "1-2", new StatementItemConfig.Builder()
                .statement("<p>For questions 1-2</p>")
                .build());
        choice1Jid = createBundleProblemItem(
                MANAGER, problem, ItemType.MULTIPLE_CHOICE, "1", multipleChoiceConfig(1, 0, "b"));
        choice2Jid = createBundleProblemItem(
                MANAGER, problem, ItemType.MULTIPLE_CHOICE, "2", multipleChoiceConfig(4, -1, "a"));
        shortAnswerJid = createBundleProblemItem(
                MANAGER, problem, ItemType.SHORT_ANSWER, "3", shortAnswerConfig(4, -1, "123"));
        essayJid = createBundleProblemItem(
                MANAGER, problem, ItemType.ESSAY, "4", essayConfig(12));
        commitProblem(MANAGER, problem, "Add items");
    }

    @BeforeEach
    void before() {
        contest = buildContestWithRoles()
                .begun()
                .problems("A", PROBLEM_1_SLUG, "B", problem.getSlug())
                .contestants(CONTESTANT, CONTESTANT_A)
                .build();
    }

    @Test
    void create_get_latest_submissions() {
        // The contestant answers an item. They see their answer, but not whether it is correct.

        submit(CONTESTANT, choice2Jid, "b");

        Map<String, ItemSubmission> answersMap = getLatestAnswers(CONTESTANT, null);
        assertThat(answersMap).containsOnlyKeys(choice2Jid);
        assertThat(answersMap.get(choice2Jid).getContainerJid()).isEqualTo(contest.getJid());
        assertThat(answersMap.get(choice2Jid).getProblemJid()).isEqualTo(problem.getJid());
        assertThat(answersMap.get(choice2Jid).getUserJid()).isEqualTo(contestant.getJid());
        assertThat(answersMap.get(choice2Jid).getAnswer()).isEqualTo("b");
        assertThat(answersMap.get(choice2Jid).getGrading()).isEmpty();
        assertThat(getSummary(CONTESTANT, null).getSubmissionsByItemJid().get(choice2Jid).getGrading()).isEmpty();

        // The manager sees how it was graded.

        assertThat(getGradings()).isEqualTo(Map.of(choice2Jid, grading(ItemVerdict.WRONG_ANSWER, -1)));

        // The contestant changes that answer, and answers the rest.

        submit(CONTESTANT, choice2Jid, "a");
        submit(CONTESTANT, choice1Jid, "a");
        submit(CONTESTANT, shortAnswerJid, "123");
        submit(CONTESTANT, essayJid, "print('hello world!')");

        assertThat(getLatestAnswers(CONTESTANT, null))
                .extractingFromEntries(entry -> entry.getKey(), entry -> entry.getValue().getAnswer())
                .containsExactlyInAnyOrder(
                        tuple(choice1Jid, "a"),
                        tuple(choice2Jid, "a"),
                        tuple(shortAnswerJid, "123"),
                        tuple(essayJid, "print('hello world!')"));
        assertThat(getGradings()).isEqualTo(Map.of(
                choice1Jid, grading(ItemVerdict.WRONG_ANSWER, 0),
                choice2Jid, grading(ItemVerdict.ACCEPTED, 4),
                shortAnswerJid, grading(ItemVerdict.ACCEPTED, 4),
                essayJid, new Grading.Builder().verdict(ItemVerdict.PENDING_MANUAL_GRADING).build()));
    }

    @Test
    void get_submission_summary() {
        var summary = getSummary(MANAGER, CONTESTANT);

        assertThat(summary.getProfile().getUsername()).isEqualTo(CONTESTANT);
        assertThat(summary.getProblemAliasesMap()).isEqualTo(Map.of(problem.getJid(), "B"));
        assertThat(summary.getProblemNamesMap()).isEqualTo(Map.of(problem.getJid(), "Quiz"));
        assertThat(summary.getItemJidsByProblemJid()).isEqualTo(Map.of(
                problem.getJid(), List.of(choice1Jid, choice2Jid, shortAnswerJid, essayJid)));
        assertThat(summary.getItemTypesMap()).isEqualTo(Map.of(
                choice1Jid, ItemType.MULTIPLE_CHOICE,
                choice2Jid, ItemType.MULTIPLE_CHOICE,
                shortAnswerJid, ItemType.SHORT_ANSWER,
                essayJid, ItemType.ESSAY));
        assertThat(summary.getSubmissionsByItemJid()).isEmpty();
        assertThat(summary.getConfig().getCanSupervise()).isTrue();
        assertThat(summary.getConfig().getCanManage()).isTrue();
    }

    @Test
    void get_submissions() {
        submit(CONTESTANT, choice2Jid, "b");
        submit(CONTESTANT_A, shortAnswerJid, "42");

        var response = submissionClient.getItemSubmissions(contestantToken, contest.getJid(), null);
        assertThat(response.getData().getPage())
                .extracting(ItemSubmission::getUserJid, ItemSubmission::getItemJid, ItemSubmission::getAnswer)
                .containsExactly(tuple(contestant.getJid(), choice2Jid, "b"));
        assertThat(response.getData().getPage().get(0).getGrading()).isEmpty();
        assertThat(response.getProfilesMap()).containsOnlyKeys(contestant.getJid());
        assertThat(response.getProblemAliasesMap()).isEqualTo(Map.of(problem.getJid(), "B"));
        assertThat(response.getItemNumbersMap()).isEqualTo(Map.of(choice2Jid, 2));
        assertThat(response.getItemTypesMap()).isEqualTo(Map.of(choice2Jid, ItemType.MULTIPLE_CHOICE));
        assertThat(response.getConfig().getCanSupervise()).isFalse();
        assertThat(response.getConfig().getCanManage()).isFalse();

        response = submissionClient.getItemSubmissions(supervisorToken, contest.getJid(), null);
        assertThat(response.getData().getPage())
                .extracting(ItemSubmission::getUserJid)
                .containsExactly(contestantA.getJid(), contestant.getJid());
        assertThat(response.getConfig().getCanSupervise()).isTrue();
        assertThat(response.getConfig().getCanManage()).isFalse();

        submit(CONTESTANT, shortAnswerJid, "42");
        response = submissionClient.getItemSubmissions(contestantToken, contest.getJid(), null);
        assertThat(response.getData().getPage()).hasSize(2);
        assertThat(response.getProblemAliasesMap()).isEqualTo(Map.of(problem.getJid(), "B"));
    }

    @Test
    void get_submissions__with_filters() {
        submit(CONTESTANT, choice2Jid, "b");
        submit(CONTESTANT_A, shortAnswerJid, "42");

        assertThat(getSubmitterJids(CONTESTANT_A, null)).containsExactly(contestantA.getJid());
        assertThat(getSubmitterJids(null, "B")).containsExactly(contestantA.getJid(), contestant.getJid());
        assertThat(getSubmitterJids(CONTESTANT, "B")).containsExactly(contestant.getJid());
    }

    @Test
    void get_latest_submissions__with_username_filter() {
        submit(CONTESTANT, choice2Jid, "b");
        submit(CONTESTANT_A, shortAnswerJid, "42");

        assertThat(getLatestAnswers(SUPERVISOR, CONTESTANT_A)).containsOnlyKeys(shortAnswerJid);
        assertThat(getSummary(SUPERVISOR, CONTESTANT_A).getSubmissionsByItemJid()).containsOnlyKeys(shortAnswerJid);

        assertThat(getLatestAnswers(CONTESTANT, CONTESTANT)).containsOnlyKeys(choice2Jid);
        assertThat(getSummary(CONTESTANT, CONTESTANT).getSubmissionsByItemJid()).containsOnlyKeys(choice2Jid);
    }

    @Test
    void regrade_submissions() {
        Problem ownProblem = useOwnProblem();
        String item1Jid = createBundleProblemItem(
                MANAGER, ownProblem, ItemType.MULTIPLE_CHOICE, "1", multipleChoiceConfig(1, 0, "b"));
        String item2Jid = createBundleProblemItem(
                MANAGER, ownProblem, ItemType.MULTIPLE_CHOICE, "2", multipleChoiceConfig(4, -1, "a"));
        commitProblem(MANAGER, ownProblem, "Add items");

        submit(CONTESTANT, item1Jid, "a");
        submit(CONTESTANT, item2Jid, "b");
        assertThat(getGradings()).isEqualTo(Map.of(
                item1Jid, grading(ItemVerdict.WRONG_ANSWER, 0),
                item2Jid, grading(ItemVerdict.WRONG_ANSWER, -1)));

        // The answer keys turn out to be wrong.
        updateChoiceItem(ownProblem, item1Jid, "1", multipleChoiceConfig(1, 0, "a"));
        updateChoiceItem(ownProblem, item2Jid, "2", multipleChoiceConfig(4, -1, "b"));

        String submission1Jid = getSummary(MANAGER, CONTESTANT).getSubmissionsByItemJid().get(item1Jid).getJid();
        submissionClient.regradeItemSubmission(managerToken, submission1Jid);
        assertThat(getGradings()).isEqualTo(Map.of(
                item1Jid, grading(ItemVerdict.ACCEPTED, 1),
                item2Jid, grading(ItemVerdict.WRONG_ANSWER, -1)));

        var params = new ContestItemSubmissionClient.RegradeItemSubmissionsParams();
        params.contestJid = contest.getJid();
        params.problemAlias = "B";
        submissionClient.regradeItemSubmissions(managerToken, params);
        assertThat(getGradings()).isEqualTo(Map.of(
                item1Jid, grading(ItemVerdict.ACCEPTED, 1),
                item2Jid, grading(ItemVerdict.ACCEPTED, 4)));
    }

    @Test
    void get_submissions__not_found() {
        assertNotFound(() -> getSubmitterJids("bogus", null)).hasMessageContaining("User 'bogus' not found.");
        assertNotFound(() -> getSubmitterJids(null, "bogus")).hasMessageContaining("Problem 'bogus' not found.");
    }

    @Test
    void get_submissions_latest_submissions_summary__forbidden() {
        submit(CONTESTANT_A, shortAnswerJid, "42");

        var params = new ContestItemSubmissionClient.GetItemSubmissionsParams();
        params.username = CONTESTANT_A;
        assertForbidden(() -> submissionClient.getItemSubmissions(contestantToken, contest.getJid(), params));
        assertForbidden(() -> getLatestAnswers(CONTESTANT, CONTESTANT_A));
        assertForbidden(() -> getSummary(CONTESTANT, CONTESTANT_A));
    }

    @Test
    void get_submission_summary__not_found() {
        for (String username : List.of(MANAGER, CONTESTANT)) {
            assertNotFound(() -> getSummary(username, "bogus")).hasMessageContaining("User 'bogus' not found.");
        }
    }

    @Test
    void create_submission__bad_request() {
        assertBadRequest(() -> submissionClient.createItemSubmission(
                contestantToken, submissionData("A", essayJid, "hello")))
                .hasMessageContaining("The type of the problem is PROGRAMMING");
        assertBadRequest(() -> submit(CONTESTANT, statementJid, "hello"))
                .hasMessageContaining("An item of type STATEMENT cannot be answered.");

        assertThat(getLatestAnswers(CONTESTANT, null)).isEmpty();
    }

    @Test
    void create_submission__not_found() {
        assertNotFound(() -> submissionClient.createItemSubmission(
                contestantToken, submissionData("bogus", essayJid, "hello")))
                .hasMessageContaining("Problem 'bogus' not found.");
    }

    @Test
    void regrade_submissions__bad_request() {
        var params = new ContestItemSubmissionClient.RegradeItemSubmissionsParams();

        assertBadRequest(() -> submissionClient.regradeItemSubmissions(adminToken, params))
                .hasMessageContaining("contestJid is required");
    }

    @Test
    void regrade_submissions__not_found() {
        Problem ownProblem = useOwnProblem();
        String itemJid = createBundleProblemItem(
                MANAGER, ownProblem, ItemType.MULTIPLE_CHOICE, "1", multipleChoiceConfig(4, -1, "a"));
        commitProblem(MANAGER, ownProblem, "Add item");

        submit(CONTESTANT, itemJid, "b");
        updateChoiceItem(ownProblem, itemJid, "1", multipleChoiceConfig(4, -1, "b"));

        var params = new ContestItemSubmissionClient.RegradeItemSubmissionsParams();
        params.contestJid = contest.getJid();
        params.problemAlias = "bogus";
        assertNotFound(() -> submissionClient.regradeItemSubmissions(managerToken, params))
                .hasMessageContaining("Problem 'bogus' not found.");

        assertThat(getGradings()).isEqualTo(Map.of(itemJid, grading(ItemVerdict.WRONG_ANSWER, -1)));
    }

    @Test
    void get_submissions__access() {
        assertAccess(token -> submissionClient.getItemSubmissions(token, contest.getJid(), null))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN, MANAGER, SUPERVISOR, CONTESTANT);
    }

    @Test
    void create_submission__access() {
        assertAccess(token -> submissionClient.createItemSubmission(token, submissionData("B", essayJid, "hello")))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN, MANAGER, SUPERVISOR, CONTESTANT);

        assertForbidden(() -> submit(USER, essayJid, "hello"))
                .hasMessageContaining("You are not a contestant");
    }

    @Test
    void regrade_submissions__access() {
        var params = new ContestItemSubmissionClient.RegradeItemSubmissionsParams();
        params.contestJid = contest.getJid();
        params.problemAlias = "B";

        submit(CONTESTANT, essayJid, "hello");
        String submissionJid = submissionClient.getItemSubmissions(contestantToken, contest.getJid(), null)
                .getData().getPage().get(0).getJid();

        assertAccess(
                token -> submissionClient.regradeItemSubmission(token, submissionJid),
                token -> submissionClient.regradeItemSubmissions(token, params))
                .unauthorized(GUEST)
                .forbidden(SUPERVISOR, CONTESTANT, USER)
                .permitted(ADMIN, MANAGER);
    }

    private void submit(String username, String itemJid, String answer) {
        submissionClient.createItemSubmission(tokenOf(username), submissionData("B", itemJid, answer));
    }

    private ItemSubmissionData submissionData(String problemAlias, String itemJid, String answer) {
        return new ItemSubmissionData.Builder()
                .containerJid(contest.getJid())
                .problemAlias(problemAlias)
                .itemJid(itemJid)
                .answer(answer)
                .build();
    }

    /** Replaces problem B with a new one, for a test that changes the answer keys. */
    private Problem useOwnProblem() {
        Problem ownProblem = createBundleProblem(MANAGER, randomString());
        problemClient.setProblems(managerToken, contest.getJid(), List.of(new ContestProblemData.Builder()
                .alias("B")
                .slug(ownProblem.getSlug())
                .status(ContestProblemStatus.OPEN)
                .build()));
        return ownProblem;
    }

    private static void updateChoiceItem(
            Problem problem,
            String itemJid,
            String meta,
            MultipleChoiceItemConfig config) {

        createClient(ProblemItemClient.class).updateItem(
                managerToken, problem.getJid(), itemJid, "en-US", new ProblemItemUpdateData.Builder()
                        .type(ItemType.MULTIPLE_CHOICE)
                        .meta(meta)
                        .config(config)
                        .build());
        commitProblem(MANAGER, problem, "Fix answer key");
    }

    private Map<String, ItemSubmission> getLatestAnswers(String username, String filterUsername) {
        var params = new ContestItemSubmissionClient.GetLatestItemSubmissionsParams();
        params.username = filterUsername;
        return submissionClient.getLatestItemSubmissions(tokenOf(username), contest.getJid(), "B", params);
    }

    private ContestSubmissionSummaryResponse getSummary(String username, String filterUsername) {
        var params = new ContestItemSubmissionClient.GetItemSubmissionSummaryParams();
        params.username = filterUsername;
        return submissionClient.getItemSubmissionSummary(tokenOf(username), contest.getJid(), params);
    }

    /** Returns the grading of each of the contestant's answers, as the manager sees them. */
    private Map<String, Grading> getGradings() {
        return Map.copyOf(Maps.transformValues(
                getSummary(MANAGER, CONTESTANT).getSubmissionsByItemJid(),
                submission -> submission.getGrading().get()));
    }

    private List<String> getSubmitterJids(String username, String problemAlias) {
        var params = new ContestItemSubmissionClient.GetItemSubmissionsParams();
        params.username = username;
        params.problemAlias = problemAlias;
        return Lists.transform(
                submissionClient.getItemSubmissions(supervisorToken, contest.getJid(), params).getData().getPage(),
                ItemSubmission::getUserJid);
    }

    private static Grading grading(ItemVerdict verdict, int score) {
        return new Grading.Builder().verdict(verdict).score(score).build();
    }
}

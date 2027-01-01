package judgels.api;

import static judgels.api.contest.clarification.ContestClarificationStatus.ANSWERED;
import static judgels.api.contest.clarification.ContestClarificationStatus.ASKED;
import static judgels.api.contest.module.ContestModuleType.CLARIFICATION;
import static judgels.api.contest.module.ContestModuleType.CLARIFICATION_TIME_LIMIT;
import static judgels.api.contest.module.ContestModuleType.PAUSE;
import static judgels.api.contest.module.ContestModuleType.REGISTRATION;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import judgels.api.contest.Contest;
import judgels.api.contest.ContestErrors;
import judgels.api.contest.ContestUpdateData;
import judgels.api.contest.clarification.ContestClarification;
import judgels.api.contest.clarification.ContestClarificationAnswerData;
import judgels.api.contest.clarification.ContestClarificationData;
import judgels.api.contest.clarification.ContestClarificationStatus;
import judgels.api.contest.module.ClarificationTimeLimitModuleConfig;
import judgels.api.contest.module.ContestModulesConfig;
import judgels.api.contest.supervisor.SupervisorManagementPermission;
import judgels.client.ContestClarificationClient;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ContestClarificationApiIntegrationTests extends BaseContestApiIntegrationTests {
    private final ContestClarificationClient clarificationClient = createClient(ContestClarificationClient.class);

    private Contest contest;

    @BeforeAll
    static void beforeAll() {
        updateProblemStatement(MANAGER, problem1, "Problem 1", "text");
        updateProblemStatement(MANAGER, problem2, "Problem 2", "text");
    }

    @BeforeEach
    void before() {
        contest = buildContestWithRoles()
                .begun()
                .supervisorWithManagementPermissions(SUPERVISOR_A, SupervisorManagementPermission.CLARIFICATION)
                .supervisors(SUPERVISOR_B)
                .contestants(CONTESTANT_A, CONTESTANT_B)
                .modules(REGISTRATION, CLARIFICATION)
                .problems("A", PROBLEM_1_SLUG, "B", PROBLEM_2_SLUG)
                .build();
    }

    @Test
    void create_answer_clarification() {
        ContestClarification asked = clarificationClient.createClarification(
                contestantAToken,
                contest.getJid(),
                new ContestClarificationData.Builder()
                        .topicJid(contest.getJid())
                        .title("Snack")
                        .question("Is snack provided?")
                        .build());

        assertThat(asked.getUserJid()).isEqualTo(contestantA.getJid());
        assertThat(asked.getTopicJid()).isEqualTo(contest.getJid());
        assertThat(asked.getTitle()).isEqualTo("Snack");
        assertThat(asked.getQuestion()).isEqualTo("Is snack provided?");
        assertThat(asked.getStatus()).isEqualTo(ASKED);
        assertThat(asked.getAnswer()).isEmpty();
        assertThat(asked.getAnswererJid()).isEmpty();
        assertThat(asked.getAnsweredTime()).isEmpty();

        ContestClarification answered = answer(asked, "Yes!");
        assertThat(answered.getStatus()).isEqualTo(ANSWERED);
        assertThat(answered.getAnswer()).contains("Yes!");
        assertThat(answered.getAnswererJid()).contains(supervisorA.getJid());
        assertThat(answered.getAnsweredTime()).isPresent();

        assertThat(getClarifications(CONTESTANT_A)).containsExactly(answered);
        assertThat(getClarifications(CONTESTANT_B)).isEmpty();
    }

    @Test
    void get_clarifications__as_supervisor() {
        ContestClarification asked = ask(CONTESTANT_A, problem1.getJid());
        ContestClarification answered = answer(ask(CONTESTANT_B, contest.getJid()), "Yes!");

        for (String username : List.of(ADMIN, MANAGER, SUPERVISOR_A, SUPERVISOR_B)) {
            var response = clarificationClient.getClarifications(tokenOf(username), contest.getJid(), null);

            assertThat(response.getData().getPage()).as(username).containsExactly(answered, asked);
            assertThat(response.getProfilesMap()).as(username)
                    .containsOnlyKeys(contestantA.getJid(), contestantB.getJid(), supervisorA.getJid());
            assertThat(response.getProblemAliasesMap()).as(username).isEqualTo(Map.of(problem1.getJid(), "A"));
            assertThat(response.getProblemNamesMap()).as(username).isEqualTo(Map.of(problem1.getJid(), "Problem 1"));
            assertThat(response.getConfig().getCanCreate()).as(username).isFalse();
            assertThat(response.getConfig().getCanSupervise()).as(username).isTrue();
            assertThat(response.getConfig().getCanManage()).as(username).isEqualTo(!username.equals(SUPERVISOR_B));
        }
    }

    @Test
    void get_clarifications__as_contestant() {
        ContestClarification asked = ask(CONTESTANT_A, problem1.getJid());
        ContestClarification answered = answer(ask(CONTESTANT_B, contest.getJid()), "Yes!");

        var responseA = clarificationClient.getClarifications(contestantAToken, contest.getJid(), null);
        assertThat(responseA.getData().getPage()).containsExactly(asked);
        assertThat(responseA.getProfilesMap()).containsOnlyKeys(contestantA.getJid());

        var responseB = clarificationClient.getClarifications(contestantBToken, contest.getJid(), null);
        assertThat(responseB.getData().getPage()).containsExactly(answered);
        assertThat(responseB.getProfilesMap()).containsOnlyKeys(contestantB.getJid(), supervisorA.getJid());

        assertThat(responseA.getProblemAliasesMap())
                .isEqualTo(Map.of(problem1.getJid(), "A", problem2.getJid(), "B"));
        assertThat(responseA.getProblemNamesMap())
                .isEqualTo(Map.of(problem1.getJid(), "Problem 1", problem2.getJid(), "Problem 2"));
        assertThat(responseA.getConfig().getCanCreate()).isTrue();
        assertThat(responseA.getConfig().getCanSupervise()).isFalse();
        assertThat(responseA.getConfig().getCanManage()).isFalse();
    }

    @Test
    void get_clarifications__with_status_filter() {
        ContestClarification asked1 = ask(CONTESTANT_A, problem1.getJid());
        ContestClarification answered1 = answer(ask(CONTESTANT_B, contest.getJid()), "Yes!");
        ContestClarification asked2 = ask(CONTESTANT_A, contest.getJid());
        ContestClarification answered2 = answer(ask(CONTESTANT_B, problem1.getJid()), "No!");

        assertThat(getClarificationsWithStatus(ASKED)).containsExactly(asked2, asked1);
        assertThat(getClarificationsWithStatus(ANSWERED)).containsExactly(answered2, answered1);
    }

    @Test
    void create_clarification__bad_request() {
        assertBadRequest(() -> ask(CONTESTANT_A, "bogus")).hasMessageContaining("Topic 'bogus' is neither");
        assertBadRequest(() -> clarificationClient.createClarification(
                contestantAToken,
                contest.getJid(),
                new ContestClarificationData.Builder()
                        .topicJid(contest.getJid())
                        .title("a".repeat(256))
                        .question("Is snack provided?")
                        .build()))
                .hasMessageContaining("The title must contain between 1 and 255 characters.");

        assertThat(getClarifications(CONTESTANT_A)).isEmpty();
    }

    @Test
    void create_clarification__forbidden() {
        contest = createUpcomingContest();

        AccessAssert createClarification = assertAccessToCreate();

        contestClient.updateContest(adminToken, contest.getJid(), new ContestUpdateData.Builder()
                .beginTime(Instant.now().minus(Duration.ofHours(3)))
                .duration(Duration.ofHours(5))
                .build());
        createClarification.forbidden(ADMIN, MANAGER, SUPERVISOR_A, SUPERVISOR_B, CONTESTANT, USER);

        enableModule(contest, CLARIFICATION);
        enableModule(contest, PAUSE);
        createClarification.forbidden(CONTESTANT);
        disableModule(contest, PAUSE);
        createClarification.permitted(CONTESTANT);

        enableModule(contest, CLARIFICATION_TIME_LIMIT, new ContestModulesConfig.Builder()
                .clarificationTimeLimit(new ClarificationTimeLimitModuleConfig.Builder()
                        .clarificationDuration(Duration.ofHours(2))
                        .build())
                .build());
        createClarification.forbidden(CONTESTANT);
        disableModule(contest, CLARIFICATION_TIME_LIMIT);
        createClarification.permitted(CONTESTANT);

        endContest(contest);
        createClarification.forbidden(CONTESTANT);
    }

    @Test
    void answer_clarification__bad_request() {
        ContestClarification answered = answer(ask(CONTESTANT_A, contest.getJid()), "Yes!");

        assertBadRequest(() -> answer(answered, "No!"))
                .hasFieldOrPropertyWithValue("type", ContestErrors.CLARIFICATION_ALREADY_ANSWERED)
                .hasMessageContaining("The clarification has already been answered.");

        assertThat(getClarifications(CONTESTANT_A)).containsExactly(answered);
    }

    @Test
    void get_clarifications__bad_request() {
        var params = new ContestClarificationClient.GetClarificationsParams();
        params.status = "BOGUS";

        assertBadRequest(() -> clarificationClient.getClarifications(supervisorAToken, contest.getJid(), params))
                .hasMessageContaining("query param status must be one of [ASKED, ANSWERED]");
    }

    @Test
    void get_clarifications__forbidden() {
        disableModule(contest, CLARIFICATION);

        assertAccess(token -> clarificationClient.getClarifications(token, contest.getJid(), null))
                .forbidden(ADMIN, MANAGER, SUPERVISOR_A, SUPERVISOR_B, CONTESTANT, USER);
    }

    @Test
    void create_clarification__access() {
        contest = createUpcomingContest();
        beginContest(contest);
        enableModule(contest, CLARIFICATION);

        assertAccessToCreate()
                .unauthorized(GUEST)
                .forbidden(ADMIN, MANAGER, SUPERVISOR_A, SUPERVISOR_B, USER)
                .permitted(CONTESTANT);
    }

    @Test
    void answer_clarification__access() {
        contest = createUpcomingContest();
        beginContest(contest);
        enableModule(contest, CLARIFICATION);

        assertAccess(token -> clarificationClient.answerClarification(
                token,
                contest.getJid(),
                ask(CONTESTANT, contest.getJid()).getJid(),
                new ContestClarificationAnswerData.Builder().answer("answer").build()))
                .unauthorized(GUEST)
                .forbidden(SUPERVISOR_B, CONTESTANT, USER)
                .permitted(ADMIN, MANAGER, SUPERVISOR_A);
    }

    @Test
    void get_clarifications__access() {
        contest = createUpcomingContest();

        AccessAssert getClarifications = assertAccess(
                token -> clarificationClient.getClarifications(token, contest.getJid(), null));

        beginContest(contest);
        enableModule(contest, CLARIFICATION);
        getClarifications
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN, MANAGER, SUPERVISOR_A, SUPERVISOR_B, CONTESTANT);

        enableModule(contest, PAUSE);
        getClarifications
                .forbidden(CONTESTANT, USER)
                .permitted(ADMIN, MANAGER, SUPERVISOR_A, SUPERVISOR_B);
    }

    private AccessAssert assertAccessToCreate() {
        return assertAccess(token -> clarificationClient.createClarification(
                token,
                contest.getJid(),
                clarificationData(contest.getJid())));
    }

    private List<ContestClarification> getClarifications(String username) {
        return clarificationClient.getClarifications(tokenOf(username), contest.getJid(), null).getData().getPage();
    }

    private List<ContestClarification> getClarificationsWithStatus(ContestClarificationStatus status) {
        var params = new ContestClarificationClient.GetClarificationsParams();
        params.status = status.name();
        return clarificationClient.getClarifications(supervisorAToken, contest.getJid(), params).getData().getPage();
    }

    private ContestClarification ask(String username, String topicJid) {
        return clarificationClient.createClarification(
                tokenOf(username),
                contest.getJid(),
                clarificationData(topicJid));
    }

    private static ContestClarificationData clarificationData(String topicJid) {
        return new ContestClarificationData.Builder()
                .topicJid(topicJid)
                .title("Title")
                .question("Question?")
                .build();
    }

    private ContestClarification answer(ContestClarification clarification, String answer) {
        return clarificationClient.answerClarification(
                supervisorAToken,
                contest.getJid(),
                clarification.getJid(),
                new ContestClarificationAnswerData.Builder().answer(answer).build());
    }

    private Contest createUpcomingContest() {
        return buildContestWithRoles()
                .supervisorWithManagementPermissions(SUPERVISOR_A, SupervisorManagementPermission.CLARIFICATION)
                .supervisors(SUPERVISOR_B)
                .build();
    }
}

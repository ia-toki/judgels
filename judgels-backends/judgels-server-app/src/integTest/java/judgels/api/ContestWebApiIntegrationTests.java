package judgels.api;

import static judgels.api.contest.module.ContestModuleType.HIDDEN;
import static judgels.api.contest.module.ContestModuleType.REGISTRATION;
import static judgels.api.contest.web.ContestTab.ANNOUNCEMENTS;
import static judgels.api.contest.web.ContestTab.CLARIFICATIONS;
import static judgels.api.contest.web.ContestTab.CONTESTANTS;
import static judgels.api.contest.web.ContestTab.EDITORIAL;
import static judgels.api.contest.web.ContestTab.FILES;
import static judgels.api.contest.web.ContestTab.LOGS;
import static judgels.api.contest.web.ContestTab.MANAGERS;
import static judgels.api.contest.web.ContestTab.PROBLEMS;
import static judgels.api.contest.web.ContestTab.SCOREBOARD;
import static judgels.api.contest.web.ContestTab.SUBMISSIONS;
import static judgels.api.contest.web.ContestTab.SUPERVISORS;
import static org.assertj.core.api.Assertions.assertThat;

import judgels.api.contest.Contest;
import judgels.api.contest.ContestRole;
import judgels.api.contest.clarification.ContestClarification;
import judgels.api.contest.clarification.ContestClarificationAnswerData;
import judgels.api.contest.clarification.ContestClarificationData;
import judgels.api.contest.clarification.ContestClarificationStatus;
import judgels.api.contest.module.ContestModuleType;
import judgels.api.contest.supervisor.SupervisorManagementPermission;
import judgels.api.contest.web.ContestState;
import judgels.api.contest.web.ContestTab;
import judgels.api.contest.web.ContestWebConfig;
import judgels.client.ContestClarificationClient;
import judgels.client.ContestWebClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ContestWebApiIntegrationTests extends BaseContestApiIntegrationTests {
    private final ContestWebClient webClient = createClient(ContestWebClient.class);
    private final ContestClarificationClient clarificationClient = createClient(ContestClarificationClient.class);

    private Contest contest;

    @BeforeEach
    void before() {
        contest = buildContestWithRoles()
                .contestants(CONTESTANT, CONTESTANT_A, CONTESTANT_B)
                .supervisorWithManagementPermissions(SUPERVISOR_A, SupervisorManagementPermission.ALL)
                .supervisors(SUPERVISOR_B)
                .modules(ContestModuleType.REGISTRATION)
                .build();
    }

    @Test
    void get_contest_with_web_config() {
        var response = webClient.getContestBySlugWithWebConfig(contestantToken, contest.getSlug());
        assertThat(response.getContest()).isEqualTo(contest);
        assertThat(response.getConfig().getRole()).isEqualTo(ContestRole.CONTESTANT);

        response = webClient.getContestByJidWithWebConfig(contestantToken, contest.getJid());
        assertThat(response.getContest()).isEqualTo(contest);
        assertThat(response.getConfig().getRole()).isEqualTo(ContestRole.CONTESTANT);
    }

    @Test
    void get_web_config__role() {
        assertRole(ADMIN, ContestRole.ADMIN, true);
        assertRole(MANAGER, ContestRole.MANAGER, true);
        assertRole(SUPERVISOR_A, ContestRole.SUPERVISOR, false);
        assertRole(SUPERVISOR_B, ContestRole.SUPERVISOR, false);
        assertRole(CONTESTANT, ContestRole.CONTESTANT, false);
        assertRole(USER, ContestRole.NONE, false);
        assertRole(GUEST, ContestRole.NONE, false);
    }

    @Test
    void get_web_config__visible_tabs__no_modules() {
        endContest(contest);

        assertVisibleTabs(ADMIN,
                ANNOUNCEMENTS, PROBLEMS, CONTESTANTS, SUPERVISORS, MANAGERS, SUBMISSIONS, SCOREBOARD, LOGS);
        assertVisibleTabs(MANAGER,
                ANNOUNCEMENTS, PROBLEMS, CONTESTANTS, SUPERVISORS, MANAGERS, SUBMISSIONS, SCOREBOARD, LOGS);
        assertVisibleTabs(SUPERVISOR_A,
                ANNOUNCEMENTS, PROBLEMS, CONTESTANTS, SUPERVISORS, SUBMISSIONS, SCOREBOARD);
        assertVisibleTabs(SUPERVISOR_B,
                ANNOUNCEMENTS, PROBLEMS, CONTESTANTS, SUBMISSIONS, SCOREBOARD);
        assertVisibleTabs(CONTESTANT,
                ANNOUNCEMENTS, PROBLEMS, SUBMISSIONS, SCOREBOARD);
        assertVisibleTabs(USER,
                ANNOUNCEMENTS, PROBLEMS, SCOREBOARD);
        assertVisibleTabs(GUEST,
                ANNOUNCEMENTS, PROBLEMS, SCOREBOARD);
    }

    @Test
    void get_web_config__visible_tabs__with_modules() {
        enableModule(contest, ContestModuleType.EDITORIAL);
        enableModule(contest, ContestModuleType.CLARIFICATION);
        enableModule(contest, ContestModuleType.FILE);
        endContest(contest);

        assertVisibleTabs(ADMIN,
                ANNOUNCEMENTS, PROBLEMS, EDITORIAL, CONTESTANTS, SUPERVISORS, MANAGERS, SUBMISSIONS, CLARIFICATIONS,
                SCOREBOARD, FILES, LOGS);
        assertVisibleTabs(MANAGER,
                ANNOUNCEMENTS, PROBLEMS, EDITORIAL, CONTESTANTS, SUPERVISORS, MANAGERS, SUBMISSIONS, CLARIFICATIONS,
                SCOREBOARD, FILES, LOGS);
        assertVisibleTabs(SUPERVISOR_A,
                ANNOUNCEMENTS, PROBLEMS, EDITORIAL, CONTESTANTS, SUPERVISORS, SUBMISSIONS, CLARIFICATIONS, SCOREBOARD,
                FILES);
        assertVisibleTabs(SUPERVISOR_B,
                ANNOUNCEMENTS, PROBLEMS, EDITORIAL, CONTESTANTS, SUBMISSIONS, CLARIFICATIONS, SCOREBOARD, FILES);
        assertVisibleTabs(CONTESTANT,
                ANNOUNCEMENTS, PROBLEMS, EDITORIAL, SUBMISSIONS, CLARIFICATIONS, SCOREBOARD);
        assertVisibleTabs(USER,
                ANNOUNCEMENTS, PROBLEMS, EDITORIAL, SCOREBOARD);
        assertVisibleTabs(GUEST,
                ANNOUNCEMENTS, PROBLEMS, EDITORIAL, SCOREBOARD);
    }

    @Test
    void get_web_config__state() {
        assertThat(getWebConfig(CONTESTANT).getState()).isEqualTo(ContestState.NOT_BEGUN);

        beginContest(contest);
        assertThat(getWebConfig(CONTESTANT).getState()).isEqualTo(ContestState.STARTED);

        enableModule(contest, ContestModuleType.PAUSE);
        assertThat(getWebConfig(CONTESTANT).getState()).isEqualTo(ContestState.PAUSED);
        disableModule(contest, ContestModuleType.PAUSE);

        endContest(contest);
        assertThat(getWebConfig(CONTESTANT).getState()).isEqualTo(ContestState.FINISHED);
    }

    @Test
    void get_web_config__state__virtual() {
        enableModule(contest, ContestModuleType.VIRTUAL);
        assertThat(getWebConfig(CONTESTANT).getState()).isEqualTo(ContestState.NOT_BEGUN);

        beginContest(contest);
        assertThat(getWebConfig(CONTESTANT).getState()).isEqualTo(ContestState.BEGUN);

        contestClient.startVirtualContest(contestantToken, contest.getJid());
        assertThat(getWebConfig(CONTESTANT).getState()).isEqualTo(ContestState.STARTED);

        endContest(contest);
        assertThat(getWebConfig(CONTESTANT).getState()).isEqualTo(ContestState.FINISHED);
    }

    @Test
    void get_web_config__clarifications() {
        enableModule(contest, ContestModuleType.CLARIFICATION);
        beginContest(contest);

        assertClarifications(CONTESTANT_A, ContestClarificationStatus.ANSWERED, 0);
        assertClarifications(CONTESTANT_B, ContestClarificationStatus.ANSWERED, 0);
        assertClarifications(SUPERVISOR_A, ContestClarificationStatus.ASKED, 0);

        String clarificationJid = ask(CONTESTANT_A).getJid();
        ask(CONTESTANT_A);
        ask(CONTESTANT_B);
        assertClarifications(CONTESTANT_A, ContestClarificationStatus.ANSWERED, 0);
        assertClarifications(CONTESTANT_B, ContestClarificationStatus.ANSWERED, 0);
        assertClarifications(SUPERVISOR_A, ContestClarificationStatus.ASKED, 3);

        clarificationClient.answerClarification(
                managerToken,
                contest.getJid(),
                clarificationJid,
                new ContestClarificationAnswerData.Builder().answer("answer").build());
        assertClarifications(CONTESTANT_A, ContestClarificationStatus.ANSWERED, 1);
        assertClarifications(CONTESTANT_B, ContestClarificationStatus.ANSWERED, 0);
        assertClarifications(SUPERVISOR_A, ContestClarificationStatus.ASKED, 2);
    }

    @Test
    void get_contest_with_web_config__access() {
        enableModule(contest, HIDDEN);

        assertAccess(token -> webClient.getContestBySlugWithWebConfig(token, contest.getSlug()))
                .notFound(CONTESTANT, GUEST)
                .permitted(ADMIN, MANAGER);
    }

    @Test
    void get_web_config__access() {
        contest = createContestWithRoles();
        AccessAssert getWebConfig = assertAccess(token -> webClient.getWebConfig(token, contest.getJid()));

        getWebConfig
                .forbidden(USER, GUEST)
                .permitted(ADMIN, MANAGER, SUPERVISOR, CONTESTANT);

        enableModule(contest, REGISTRATION);
        getWebConfig.permitted(ADMIN, MANAGER, SUPERVISOR, CONTESTANT, USER, GUEST);

        enableModule(contest, HIDDEN);
        getWebConfig
                .forbidden(SUPERVISOR, CONTESTANT, USER, GUEST)
                .permitted(ADMIN, MANAGER);
    }

    private ContestWebConfig getWebConfig(String username) {
        return webClient.getWebConfig(tokenOf(username), contest.getJid());
    }

    private void assertRole(String username, ContestRole role, boolean canManage) {
        assertThat(getWebConfig(username).getRole()).as(username).isEqualTo(role);
        assertThat(getWebConfig(username).canManage()).as(username).isEqualTo(canManage);
    }

    private void assertVisibleTabs(String username, ContestTab... tabs) {
        assertThat(getWebConfig(username).getVisibleTabs()).as(username).containsExactlyInAnyOrder(tabs);
    }

    private void assertClarifications(String username, ContestClarificationStatus status, int count) {
        assertThat(getWebConfig(username).getClarificationStatus()).as(username).isEqualTo(status);
        assertThat(getWebConfig(username).getClarificationCount()).as(username).isEqualTo(count);
    }

    private ContestClarification ask(String username) {
        return clarificationClient.createClarification(
                tokenOf(username),
                contest.getJid(),
                new ContestClarificationData.Builder()
                        .topicJid(contest.getJid())
                        .title("Title")
                        .question("Question?")
                        .build());
    }
}

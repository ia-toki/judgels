package judgels.api;

import static judgels.api.contest.module.ContestModuleType.FROZEN_SCOREBOARD;
import static judgels.api.contest.module.ContestModuleType.REGISTRATION;
import static judgels.api.contest.problem.ContestProblemStatus.CLOSED;
import static judgels.api.contest.problem.ContestProblemStatus.OPEN;
import static judgels.api.contest.scoreboard.ContestScoreboardType.FROZEN;
import static judgels.api.contest.scoreboard.ContestScoreboardType.OFFICIAL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import judgels.api.catalog.problem.Problem;
import judgels.api.contest.Contest;
import judgels.api.contest.ContestStyle;
import judgels.api.contest.module.ContestModulesConfig;
import judgels.api.contest.module.FrozenScoreboardModuleConfig;
import judgels.api.contest.problem.ContestProblemData;
import judgels.api.contest.scoreboard.ContestScoreboardResponse;
import judgels.api.contest.scoreboard.ContestScoreboardType;
import judgels.api.contest.scoreboard.IoiScoreboard;
import judgels.api.contest.scoreboard.IoiScoreboard.IoiScoreboardEntry;
import judgels.api.contest.supervisor.SupervisorManagementPermission;
import judgels.client.ContestScoreboardClient;
import judgels.client.ContestSubmissionClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ContestScoreboardApiIntegrationTests extends BaseContestApiIntegrationTests {
    private final ContestScoreboardClient scoreboardClient = createClient(ContestScoreboardClient.class);
    private final ContestSubmissionClient submissionClient = createClient(ContestSubmissionClient.class);

    private Contest contest;

    @BeforeEach
    void before() {
        contest = buildContestWithRoles()
                .style(ContestStyle.IOI)
                .begun()
                .supervisorWithManagementPermissions(SUPERVISOR_A, SupervisorManagementPermission.SCOREBOARD)
                .supervisors(SUPERVISOR_B)
                .contestants(CONTESTANT, CONTESTANT_A, CONTESTANT_B)
                .modules(REGISTRATION)
                .problems("A", PROBLEM_1_SLUG, "B", PROBLEM_2_SLUG)
                .build();
    }

    @Test
    void submit_get_scoreboard() {
        submit(CONTESTANT_A, problem1, "wa-30.cpp");
        submit(CONTESTANT_A, problem2, "ac.cpp");
        submit(CONTESTANT_B, problem1, "ac.cpp");
        submit(CONTESTANT_B, problem2, "wa-50.cpp");

        awaitScoreboard(CONTESTANT, OFFICIAL, 280);
        assertThat(getEntries(CONTESTANT))
                .extracting(
                        IoiScoreboardEntry::getRank,
                        IoiScoreboardEntry::getContestantJid,
                        IoiScoreboardEntry::getScores)
                .containsExactly(
                        tuple(1, contestantB.getJid(), List.of(Optional.of(100), Optional.of(50))),
                        tuple(2, contestantA.getJid(), List.of(Optional.of(30), Optional.of(100))),
                        tuple(3, contestant.getJid(), List.of(Optional.empty(), Optional.empty())));

        submit(CONTESTANT_A, problem1, "wa-60.cpp");
        awaitScoreboard(CONTESTANT, OFFICIAL, 310);
        assertThat(getEntries(CONTESTANT))
                .extracting(IoiScoreboardEntry::getContestantJid)
                .containsExactly(contestantA.getJid(), contestantB.getJid(), contestant.getJid());

        assertThat(scoreboardClient.getScoreboard(userToken, contest.getJid(), null).get().getProfilesMap())
                .containsOnlyKeys(contestantA.getJid(), contestantB.getJid(), contestant.getJid());
    }

    @Test
    void get_scoreboard__frozen() {
        submit(CONTESTANT_A, problem1, "ac.cpp");
        awaitScoreboard(CONTESTANT, OFFICIAL, 100);

        // Freeze from before the contest began, so that no submission shows up in the frozen scoreboard.
        enableModule(contest, FROZEN_SCOREBOARD, new ContestModulesConfig.Builder()
                .frozenScoreboard(new FrozenScoreboardModuleConfig.Builder()
                        .isOfficialScoreboardAllowed(false)
                        .freezeDurationBeforeEndTime(Duration.ofDays(1))
                        .build())
                .build());
        awaitScoreboard(CONTESTANT, FROZEN, 0);

        for (String username : List.of(CONTESTANT, USER, GUEST)) {
            assertThat(getScoreboard(username, false).getData().getType()).as(username).isEqualTo(FROZEN);
        }
        for (String username : List.of(ADMIN, MANAGER, SUPERVISOR_A, SUPERVISOR_B)) {
            assertThat(getScoreboard(username, false).getData().getType()).as(username).isEqualTo(OFFICIAL);
            assertThat(getScoreboard(username, true).getData().getType()).as(username).isEqualTo(FROZEN);
        }
        assertThat(getTotalScores(SUPERVISOR_B)).isEqualTo(100);
    }

    @Test
    void get_scoreboard__config() {
        awaitScoreboard(CONTESTANT, OFFICIAL, 0);

        for (String username : List.of(ADMIN, MANAGER, SUPERVISOR_A)) {
            assertThat(getScoreboard(username, false).getConfig().getCanRefresh()).as(username).isTrue();
        }
        for (String username : List.of(SUPERVISOR_B, CONTESTANT, USER, GUEST)) {
            assertThat(getScoreboard(username, false).getConfig().getCanRefresh()).as(username).isFalse();
        }

        for (String username : List.of(ADMIN, SUPERVISOR_B, CONTESTANT)) {
            assertThat(getScoreboard(username, false).getConfig().getCanViewOfficialAndFrozen()).as(username).isFalse();
        }

        endContest(contest);
        enableModule(contest, FROZEN_SCOREBOARD);
        awaitScoreboard(CONTESTANT, FROZEN, 0);
        for (String username : List.of(ADMIN, MANAGER, SUPERVISOR_A, SUPERVISOR_B)) {
            assertThat(getScoreboard(username, false).getConfig().getCanViewOfficialAndFrozen()).as(username).isTrue();
        }
        for (String username : List.of(CONTESTANT, USER, GUEST)) {
            assertThat(getScoreboard(username, false).getConfig().getCanViewOfficialAndFrozen()).as(username).isFalse();
        }
    }

    @Test
    void get_scoreboard__closed_problems() {
        problemClient.setProblems(managerToken, contest.getJid(), List.of(
                new ContestProblemData.Builder().alias("A").slug(PROBLEM_1_SLUG).status(OPEN).build(),
                new ContestProblemData.Builder().alias("B").slug(PROBLEM_2_SLUG).status(CLOSED).build()));
        awaitScoreboard(CONTESTANT, OFFICIAL, 0);

        assertThat(getScoreboard(SUPERVISOR_A, false).getData().getScoreboard().getState().getProblemJids())
                .containsExactly(problem1.getJid());

        var params = new ContestScoreboardClient.GetScoreboardParams();
        params.showClosedProblems = true;
        var response = scoreboardClient.getScoreboard(supervisorAToken, contest.getJid(), params).get();
        assertThat(response.getData().getScoreboard().getState().getProblemJids())
                .containsExactly(problem1.getJid(), problem2.getJid());
    }

    @Test
    void get_scoreboard__access() {
        contest = buildContestWithRoles()
                .style(ContestStyle.IOI)
                .supervisorWithManagementPermissions(SUPERVISOR_A, SupervisorManagementPermission.SCOREBOARD)
                .supervisors(SUPERVISOR_B)
                .problems("A", PROBLEM_1_SLUG, "B", PROBLEM_2_SLUG)
                .build();
        AccessAssert getScoreboard = assertAccess(
                token -> scoreboardClient.getScoreboard(token, contest.getJid(), null));

        getScoreboard
                .forbidden(CONTESTANT, USER, GUEST)
                .permitted(ADMIN, MANAGER, SUPERVISOR_A, SUPERVISOR_B);

        beginContest(contest);
        getScoreboard
                .forbidden(USER, GUEST)
                .permitted(ADMIN, MANAGER, SUPERVISOR_A, SUPERVISOR_B, CONTESTANT);

        enableModule(contest, REGISTRATION);
        getScoreboard.permitted(USER, GUEST);
    }

    @Test
    void get_scoreboard__access__show_closed_problems() {
        disableModule(contest, REGISTRATION);

        var params = new ContestScoreboardClient.GetScoreboardParams();
        params.showClosedProblems = true;

        assertAccess(token -> scoreboardClient.getScoreboard(token, contest.getJid(), params))
                .forbidden(CONTESTANT, USER, GUEST)
                .permitted(ADMIN, MANAGER, SUPERVISOR_A, SUPERVISOR_B);
    }

    @Test
    void refresh_scoreboard__access() {
        assertAccess(token -> scoreboardClient.refreshScoreboard(token, contest.getJid()))
                .forbidden(SUPERVISOR_B, CONTESTANT, USER)
                .permitted(ADMIN, MANAGER, SUPERVISOR_A);
    }

    private void submit(String username, Problem problem, String filename) {
        submissionClient.createSubmission(
                tokenOf(username),
                contest.getJid(),
                problem.getJid(),
                "Cpp11",
                sourceFile(filename));
    }

    /** Refreshes the scoreboard until the user sees one of this type, with this sum of all contestants' scores. */
    private void awaitScoreboard(String username, ContestScoreboardType type, int totalScores) {
        await().until(() -> {
            // A refresh is skipped while another one is in progress, so ask again on each attempt.
            scoreboardClient.refreshScoreboard(managerToken, contest.getJid());
            var response = scoreboardClient.getScoreboard(tokenOf(username), contest.getJid(), null);
            return response.isPresent()
                    && response.get().getData().getType() == type
                    && getTotalScores(username) == totalScores;
        });
    }

    private ContestScoreboardResponse getScoreboard(String username, boolean frozen) {
        var params = new ContestScoreboardClient.GetScoreboardParams();
        params.frozen = frozen;
        return scoreboardClient.getScoreboard(tokenOf(username), contest.getJid(), params).get();
    }

    private List<IoiScoreboardEntry> getEntries(String username) {
        return ((IoiScoreboard) getScoreboard(username, false).getData().getScoreboard()).getContent().getEntries();
    }

    private int getTotalScores(String username) {
        return getEntries(username).stream().mapToInt(IoiScoreboardEntry::getTotalScores).sum();
    }
}

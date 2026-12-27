package judgels.api;

import static judgels.api.contest.announcement.ContestAnnouncementStatus.PUBLISHED;
import static judgels.api.contest.module.ContestModuleType.CLARIFICATION;
import static judgels.api.contest.module.ContestModuleType.REGISTRATION;
import static judgels.api.contest.problem.ContestProblemStatus.OPEN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import judgels.api.catalog.problem.Problem;
import judgels.api.contest.Contest;
import judgels.api.contest.ContestCreateData;
import judgels.api.contest.ContestStyle;
import judgels.api.contest.ContestUpdateData;
import judgels.api.contest.announcement.ContestAnnouncementData;
import judgels.api.contest.clarification.ContestClarification;
import judgels.api.contest.clarification.ContestClarificationAnswerData;
import judgels.api.contest.clarification.ContestClarificationData;
import judgels.api.contest.problem.ContestProblem;
import judgels.api.contest.problem.ContestProblemData;
import judgels.api.contest.rating.ContestRating;
import judgels.api.contest.scoreboard.IcpcScoreboard;
import judgels.api.contest.scoreboard.IcpcScoreboard.IcpcScoreboardEntry;
import judgels.api.contest.web.ContestWebConfig;
import judgels.api.user.rating.UserRating;
import judgels.api.user.rating.UserRatingUpdateData;
import judgels.client.ContestAnnouncementClient;
import judgels.client.ContestClarificationClient;
import judgels.client.ContestRatingClient;
import judgels.client.ContestScoreboardClient;
import judgels.client.ContestSubmissionClient;
import judgels.client.ContestWebClient;
import judgels.client.UserRatingClient;
import judgels.grading.api.Verdict;
import org.junit.jupiter.api.Test;

/** Follows a whole contest through the APIs, the way its admin, manager and contestants use them. */
class ContestFlowIntegrationTests extends BaseContestApiIntegrationTests {
    private final ContestAnnouncementClient announcementClient = createClient(ContestAnnouncementClient.class);
    private final ContestClarificationClient clarificationClient = createClient(ContestClarificationClient.class);
    private final ContestSubmissionClient submissionClient = createClient(ContestSubmissionClient.class);
    private final ContestScoreboardClient scoreboardClient = createClient(ContestScoreboardClient.class);
    private final ContestWebClient webClient = createClient(ContestWebClient.class);
    private final ContestRatingClient contestRatingClient = createClient(ContestRatingClient.class);
    private final UserRatingClient userRatingClient = createClient(UserRatingClient.class);

    private Contest contest;

    @Test
    void run_rated_contest() {
        // The admin creates the contest and hands it over to a manager, who sets it up.

        contest = contestClient.createContest(adminToken, new ContestCreateData.Builder()
                .slug("open-contest")
                .build());
        managerClient.addManagers(adminToken, contest.getJid(), Set.of(MANAGER));

        contest = contestClient.updateContest(managerToken, contest.getJid(), new ContestUpdateData.Builder()
                .name("Open Contest")
                .style(ContestStyle.ICPC)
                .beginTime(Instant.now().plus(Duration.ofHours(1)))
                .duration(Duration.ofHours(5))
                .build());
        problemClient.setProblems(managerToken, contest.getJid(), List.of(
                new ContestProblemData.Builder().alias("A").slug(PROBLEM_1_SLUG).status(OPEN).build(),
                new ContestProblemData.Builder().alias("B").slug(PROBLEM_2_SLUG).status(OPEN).build()));
        enableModule(contest, REGISTRATION);
        enableModule(contest, CLARIFICATION);

        // Users find the contest and register, but can't see the problems yet.

        assertThat(contestClient.getActiveContests(userAToken).getData()).containsExactly(contest);

        contestantClient.registerMyselfAsContestant(userAToken, contest.getJid());
        contestantClient.registerMyselfAsContestant(userBToken, contest.getJid());
        assertThat(contestantClient.getApprovedContestants(userAToken, contest.getJid()).getData())
                .containsExactlyInAnyOrder(userA.getJid(), userB.getJid());

        assertForbidden(() -> problemClient.getProblems(userAToken, contest.getJid()));
        assertForbidden(() -> submit(USER_A, problem1, "ac.cpp"));

        // The contest begins.

        beginContest(contest);
        assertThat(problemClient.getProblems(userAToken, contest.getJid()).getData())
                .extracting(ContestProblem::getAlias)
                .containsExactly("A", "B");

        // A contestant asks about a problem. The manager answers, and announces it to everyone.

        ContestClarification clarification = clarificationClient.createClarification(
                userAToken,
                contest.getJid(),
                new ContestClarificationData.Builder()
                        .topicJid(problem1.getJid())
                        .title("Limits")
                        .question("Can N be 0?")
                        .build());
        assertThat(getWebConfig(MANAGER).getClarificationCount()).isEqualTo(1);

        clarificationClient.answerClarification(
                managerToken,
                contest.getJid(),
                clarification.getJid(),
                new ContestClarificationAnswerData.Builder().answer("No").build());
        announcementClient.createAnnouncement(managerToken, contest.getJid(), new ContestAnnouncementData.Builder()
                .title("Problem A")
                .content("N is at least 1")
                .status(PUBLISHED)
                .build());
        assertThat(getWebConfig(MANAGER).getClarificationCount()).isZero();
        assertThat(getWebConfig(USER_A).getClarificationCount()).isEqualTo(1);
        assertThat(getWebConfig(USER_B).getClarificationCount()).isZero();
        assertThat(getWebConfig(USER_B).getAnnouncementCount()).isEqualTo(1);

        // They submit their solutions, which are graded. User A solves one problem, and user B solves both.

        submit(USER_A, problem1, "wa.cpp");
        submit(USER_A, problem1, "ac.cpp");
        submit(USER_B, problem1, "ac.cpp");
        submit(USER_B, problem2, "ac.cpp");
        awaitVerdicts(USER_A, Verdict.ACCEPTED, Verdict.WRONG_ANSWER);
        awaitVerdicts(USER_B, Verdict.ACCEPTED, Verdict.ACCEPTED);

        List<IcpcScoreboardEntry> entries = awaitScoreboardEntries(USER_A, 3);
        assertThat(entries)
                .extracting(
                        IcpcScoreboardEntry::getRank,
                        IcpcScoreboardEntry::getContestantJid,
                        IcpcScoreboardEntry::getTotalAccepted,
                        IcpcScoreboardEntry::getAttemptsList)
                .containsExactly(
                        tuple(1, userB.getJid(), 2, List.of(1, 1)),
                        tuple(2, userA.getJid(), 1, List.of(2, 0)));

        // The contest ends, so nobody can submit anymore.

        endContest(contest);
        assertForbidden(() -> submit(USER_A, problem2, "ac.cpp"));
        assertThat(contestClient.getActiveContests(userAToken).getData()).isEmpty();

        // The admin applies the rating changes: the winner gains rating, and the other loses some.

        var pendingRating = contestRatingClient.getContestsPendingRating(adminToken);
        assertThat(pendingRating.getData()).extracting(Contest::getJid).containsExactly(contest.getJid());

        Map<String, UserRating> ratingsMap =
                pendingRating.getRatingChangesMap().get(contest.getJid()).getRatingsMap();
        assertThat(ratingsMap).containsOnlyKeys(userA.getJid(), userB.getJid());
        assertThat(ratingsMap.get(userA.getJid()).getPublicRating()).isLessThan(2000);
        assertThat(ratingsMap.get(userB.getJid()).getPublicRating()).isGreaterThan(1000);

        userRatingClient.updateRatings(adminToken, new UserRatingUpdateData.Builder()
                .time(Instant.now())
                .eventJid(contest.getJid())
                .ratingsMap(ratingsMap)
                .build());

        assertThat(contestRatingClient.getContestsPendingRating(adminToken).getData()).isEmpty();

        var ratingHistory = contestRatingClient.getRatingHistory(USER_B);
        assertThat(ratingHistory.getData()).contains(new ContestRating.Builder()
                .contestJid(contest.getJid())
                .rating(ratingsMap.get(userB.getJid()))
                .build());
        assertThat(ratingHistory.getContestsMap().get(contest.getJid()).getName()).isEqualTo("Open Contest");
    }

    private void submit(String username, Problem problem, String filename) {
        submissionClient.createSubmission(
                tokenOf(username),
                contest.getJid(),
                problem.getJid(),
                "Cpp11",
                sourceFile(filename));
    }

    /** Waits until the user's submissions have these verdicts, latest first. */
    private void awaitVerdicts(String username, Verdict... verdicts) {
        await().untilAsserted(() -> assertThat(
                submissionClient.getSubmissions(tokenOf(username), contest.getJid(), null).getData().getPage())
                .extracting(submission -> submission.getLatestGrading().get().getVerdict())
                .containsExactly(verdicts));
    }

    private List<IcpcScoreboardEntry> awaitScoreboardEntries(String username, int totalAccepted) {
        return awaitResult(
                () -> {
                    // A refresh is skipped while another one is in progress, so ask again on each attempt.
                    scoreboardClient.refreshScoreboard(managerToken, contest.getJid());
                    return scoreboardClient.getScoreboard(tokenOf(username), contest.getJid(), null)
                            .map(response -> (IcpcScoreboard) response.getData().getScoreboard())
                            .map(scoreboard -> scoreboard.getContent().getEntries())
                            .orElse(List.of());
                },
                entries -> entries.stream().mapToInt(IcpcScoreboardEntry::getTotalAccepted).sum() == totalAccepted);
    }

    private ContestWebConfig getWebConfig(String username) {
        return webClient.getWebConfig(tokenOf(username), contest.getJid());
    }
}

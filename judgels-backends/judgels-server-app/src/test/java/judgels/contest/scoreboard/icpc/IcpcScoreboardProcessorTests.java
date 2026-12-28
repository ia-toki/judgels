package judgels.contest.scoreboard.icpc;

import static judgels.api.contest.scoreboard.IcpcScoreboard.IcpcScoreboardProblemState.ACCEPTED;
import static judgels.api.contest.scoreboard.IcpcScoreboard.IcpcScoreboardProblemState.FIRST_ACCEPTED;
import static judgels.api.contest.scoreboard.IcpcScoreboard.IcpcScoreboardProblemState.FROZEN;
import static judgels.api.contest.scoreboard.IcpcScoreboard.IcpcScoreboardProblemState.NOT_ACCEPTED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import judgels.api.contest.contestant.ContestContestant;
import judgels.api.contest.module.IcpcStyleModuleConfig;
import judgels.api.contest.scoreboard.IcpcScoreboard.IcpcScoreboardEntry;
import judgels.api.contest.scoreboard.ScoreboardEntry;
import judgels.api.contest.scoreboard.ScoreboardState;
import judgels.api.submission.programming.Submission;
import judgels.contest.scoreboard.BaseProgrammingScoreboardProcessorTests;
import judgels.contest.scoreboard.ScoreboardProcessParams;
import judgels.contest.scoreboard.ScoreboardProcessResult;
import judgels.grading.api.ScoringConfig;
import judgels.grading.api.Verdict;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class IcpcScoreboardProcessorTests extends BaseProgrammingScoreboardProcessorTests {
    IcpcScoreboardProcessorTests() {
        super(new IcpcScoreboardProcessor());
    }

    @Test
    void time_calculation() {
        List<Submission> submissions = List.of(
                createSubmission(1, 300, "c1", "p1", 100, Verdict.ACCEPTED),
                createSubmission(2, 340, "c1", "p1", 0, Verdict.COMPILATION_ERROR),
                createSubmission(3, 360, "c2", "p2", 100, Verdict.ACCEPTED),
                createSubmission(4, 400, "c1", "p2", 0, Verdict.TIME_LIMIT_EXCEEDED),
                createSubmission(5, 410, "c1", "p2", 100, Verdict.ACCEPTED),
                createSubmission(6, 900, "c2", "p1", 100, Verdict.ACCEPTED),
                createSubmission(7, 920, "c2", "p1", 0, Verdict.COMPILATION_ERROR));

        ScoreboardProcessResult result = process(params().programmingSubmissions(submissions));

        assertThat(result.getEntries()).containsExactly(
                entry(1, "c2")
                        .totalAccepted(2)
                        .totalPenalties(11)
                        .lastAcceptedPenalty(600000)
                        .addAttemptsList(1, 1)
                        .addPenaltyList(10, 1)
                        .addProblemStateList(ACCEPTED, FIRST_ACCEPTED)
                        .build(),
                entry(2, "c1")
                        .totalAccepted(2)
                        .totalPenalties(1010)
                        .lastAcceptedPenalty(350000)
                        .addAttemptsList(1, 2)
                        .addPenaltyList(4, 6)
                        .addProblemStateList(FIRST_ACCEPTED, ACCEPTED)
                        .build());
    }

    @Test
    void unofficial_contestants_are_shown_but_not_ranked() {
        // Sorted order is c2 (2 solved), then c3 (1 solved, earlier), then c1 (1 solved, later).
        List<Submission> submissions = List.of(
                createSubmission(1, 300, "c2", "p1", 100, Verdict.ACCEPTED),
                createSubmission(2, 360, "c2", "p2", 100, Verdict.ACCEPTED),
                createSubmission(3, 300, "c3", "p1", 100, Verdict.ACCEPTED),
                createSubmission(4, 400, "c1", "p2", 100, Verdict.ACCEPTED));

        ScoreboardProcessResult result = process(params()
                .contestContestantsMap(contestants(contestant("c1"), contestant("c2"), contestant("c3")))
                .programmingSubmissions(submissions)
                .unofficialContestantJids(Set.of("c3")));

        // c3 is unofficial: shown in place but rank 0; official c1/c2 get dense ranks 1 and 2.
        assertThat(result.getEntries())
                .extracting(ScoreboardEntry::getContestantJid, ScoreboardEntry::getRank)
                .containsExactly(tuple("c2", 1), tuple("c3", 0), tuple("c1", 2));
    }

    @Nested
    class ProblemOrdering {
        private List<Submission> submissions = List.of(
                createSubmission(1, 900, "c2", "p1", 100, Verdict.ACCEPTED),
                createSubmission(2, 300, "c1", "p2", 100, Verdict.ACCEPTED));

        @Test
        void base_case() {
            ScoreboardProcessResult result = process(params().programmingSubmissions(submissions));

            assertThat(result.getEntries()).containsExactly(
                    entry(1, "c1")
                            .totalAccepted(1)
                            .totalPenalties(4)
                            .lastAcceptedPenalty(240000)
                            .addAttemptsList(0, 1)
                            .addPenaltyList(0, 4)
                            .addProblemStateList(NOT_ACCEPTED, FIRST_ACCEPTED)
                            .build(),
                    entry(2, "c2")
                            .totalAccepted(1)
                            .totalPenalties(10)
                            .lastAcceptedPenalty(600000)
                            .addAttemptsList(1, 0)
                            .addPenaltyList(10, 0)
                            .addProblemStateList(FIRST_ACCEPTED, NOT_ACCEPTED)
                            .build());
        }

        @Test
        void reversed_case() {
            ScoreboardState state = new ScoreboardState.Builder()
                    .addProblemJids("p2", "p1")
                    .addProblemAliases("B", "A")
                    .build();

            ScoreboardProcessResult result = process(params()
                    .scoreboardState(state)
                    .programmingSubmissions(submissions));

            assertThat(result.getEntries()).containsExactly(
                    entry(1, "c1")
                            .totalAccepted(1)
                            .totalPenalties(4)
                            .lastAcceptedPenalty(240000)
                            .addAttemptsList(1, 0)
                            .addPenaltyList(4, 0)
                            .addProblemStateList(FIRST_ACCEPTED, NOT_ACCEPTED)
                            .build(),
                    entry(2, "c2")
                            .totalAccepted(1)
                            .totalPenalties(10)
                            .lastAcceptedPenalty(600000)
                            .addAttemptsList(0, 1)
                            .addPenaltyList(0, 10)
                            .addProblemStateList(NOT_ACCEPTED, FIRST_ACCEPTED)
                            .build());
        }
    }

    @Nested
    class Sorting {
        @Test
        void solve_over_penalty() {
            List<Submission> submissions = List.of(
                    createSubmission(1, 300, "c1", "p1", 100, Verdict.ACCEPTED),
                    createSubmission(2, 360, "c2", "p2", 100, Verdict.ACCEPTED),
                    createSubmission(3, 900, "c2", "p1", 100, Verdict.ACCEPTED));

            ScoreboardProcessResult result = process(params().programmingSubmissions(submissions));

            assertThat(result.getEntries()).containsExactly(
                    entry(1, "c2")
                            .totalAccepted(2)
                            .totalPenalties(11)
                            .lastAcceptedPenalty(600000)
                            .addAttemptsList(1, 1)
                            .addPenaltyList(10, 1)
                            .addProblemStateList(ACCEPTED, FIRST_ACCEPTED)
                            .build(),
                    entry(2, "c1")
                            .totalAccepted(1)
                            .totalPenalties(4)
                            .lastAcceptedPenalty(240000)
                            .addAttemptsList(1, 0)
                            .addPenaltyList(4, 0)
                            .addProblemStateList(FIRST_ACCEPTED, NOT_ACCEPTED)
                            .build());
        }

        @Test
        void penalty_as_tiebreaker() {
            List<Submission> submissions = List.of(
                    createSubmission(1, 900, "c2", "p1", 100, Verdict.ACCEPTED),
                    createSubmission(2, 900, "c1", "p1", 100, Verdict.ACCEPTED));

            ScoreboardProcessResult result = process(params().programmingSubmissions(submissions));

            assertThat(result.getEntries()).containsExactly(
                    entry(1, "c2")
                            .totalAccepted(1)
                            .totalPenalties(10)
                            .lastAcceptedPenalty(600000)
                            .addAttemptsList(1, 0)
                            .addPenaltyList(10, 0)
                            .addProblemStateList(FIRST_ACCEPTED, NOT_ACCEPTED)
                            .build(),
                    entry(2, "c1")
                            .totalAccepted(1)
                            .totalPenalties(14)
                            .lastAcceptedPenalty(840000)
                            .addAttemptsList(1, 0)
                            .addPenaltyList(14, 0)
                            .addProblemStateList(ACCEPTED, NOT_ACCEPTED)
                            .build());
        }

        @Test
        void same_rank_if_equal() {
            List<Submission> submissions = List.of(
                    createSubmission(1, 660, "c1", "p1", 100, Verdict.ACCEPTED),
                    createSubmission(2, 900, "c2", "p1", 100, Verdict.ACCEPTED),
                    createSubmission(3, 900, "c3", "p1", 100, Verdict.ACCEPTED));

            ScoreboardProcessResult result = process(params()
                    .contestContestantsMap(contestants(
                            contestant("c1"),
                            contestant("c2", Instant.ofEpochSecond(300)),
                            contestant("c3")))
                    .programmingSubmissions(submissions));

            assertThat(result.getEntries()).containsExactly(
                    entry(1, "c1")
                            .totalAccepted(1)
                            .totalPenalties(10)
                            .lastAcceptedPenalty(600000)
                            .addAttemptsList(1, 0)
                            .addPenaltyList(10, 0)
                            .addProblemStateList(FIRST_ACCEPTED, NOT_ACCEPTED)
                            .build(),
                    entry(1, "c2")
                            .totalAccepted(1)
                            .totalPenalties(10)
                            .lastAcceptedPenalty(600000)
                            .addAttemptsList(1, 0)
                            .addPenaltyList(10, 0)
                            .addProblemStateList(ACCEPTED, NOT_ACCEPTED)
                            .build(),
                    entry(3, "c3")
                            .totalAccepted(1)
                            .totalPenalties(14)
                            .lastAcceptedPenalty(840000)
                            .addAttemptsList(1, 0)
                            .addPenaltyList(14, 0)
                            .addProblemStateList(ACCEPTED, NOT_ACCEPTED)
                            .build());
        }

        @Test
        void zero_points_ordering() {
            List<Submission> submissions = List.of(
                    createSubmission(1, 660, "c1", "p1", 0, Verdict.WRONG_ANSWER),
                    createSubmission(2, 900, "c1", "p2", 0, Verdict.WRONG_ANSWER),
                    createSubmission(3, 900, "c3", "p2", 0, Verdict.WRONG_ANSWER));

            ScoreboardProcessResult result = process(params()
                    .contestContestantsMap(contestants(contestant("c1"), contestant("c2"), contestant("c3")))
                    .programmingSubmissions(submissions));

            assertThat(result.getEntries()).containsExactly(
                    entry(1, "c1")
                            .totalAccepted(0)
                            .totalPenalties(0)
                            .lastAcceptedPenalty(0)
                            .addAttemptsList(1, 1)
                            .addPenaltyList(0, 0)
                            .addProblemStateList(NOT_ACCEPTED, NOT_ACCEPTED)
                            .build(),
                    entry(1, "c3")
                            .totalAccepted(0)
                            .totalPenalties(0)
                            .lastAcceptedPenalty(0)
                            .addAttemptsList(0, 1)
                            .addPenaltyList(0, 0)
                            .addProblemStateList(NOT_ACCEPTED, NOT_ACCEPTED)
                            .build(),
                    entry(1, "c2")
                            .totalAccepted(0)
                            .totalPenalties(0)
                            .lastAcceptedPenalty(0)
                            .addAttemptsList(0, 0)
                            .addPenaltyList(0, 0)
                            .addProblemStateList(NOT_ACCEPTED, NOT_ACCEPTED)
                            .build());
        }
    }

    @Nested
    class PendingAfterFreeze {
        private Map<String, Instant> contestFreezeTimesMap = Map.of(CONTEST_JID, Instant.ofEpochSecond(500));

        private List<Submission> baseSubmissions = List.of(
                createSubmission(1, 100, "c1", "p1", 100, Verdict.ACCEPTED),
                createSubmission(2, 400, "c2", "p2", 100, Verdict.ACCEPTED),
                createSubmission(3, 450, "c2", "p1", 100, Verdict.ACCEPTED));

        @Test
        void no_pending() {
            ScoreboardProcessResult result = process(params()
                    .contestFreezeTimesMap(contestFreezeTimesMap)
                    .programmingSubmissions(baseSubmissions));

            assertThat(result.getEntries()).containsExactly(
                    entry(1, "c2")
                            .totalAccepted(2)
                            .totalPenalties(5)
                            .lastAcceptedPenalty(150000)
                            .addAttemptsList(1, 1)
                            .addPenaltyList(3, 2)
                            .addProblemStateList(ACCEPTED, FIRST_ACCEPTED)
                            .build(),
                    entry(2, "c1")
                            .totalAccepted(1)
                            .totalPenalties(1)
                            .lastAcceptedPenalty(40000)
                            .addAttemptsList(1, 0)
                            .addPenaltyList(1, 0)
                            .addProblemStateList(FIRST_ACCEPTED, NOT_ACCEPTED)
                            .build());
        }

        @Test
        void pending_does_not_overwrite_accepted() {
            List<Submission> submissions = new ArrayList<>(baseSubmissions);
            submissions.add(createSubmission(4, 501, "c1", "p1", 100, Verdict.ACCEPTED));

            ScoreboardProcessResult result = process(params()
                    .contestFreezeTimesMap(contestFreezeTimesMap)
                    .programmingSubmissions(submissions));

            assertThat(result.getEntries()).containsExactly(
                    entry(1, "c2")
                            .totalAccepted(2)
                            .totalPenalties(5)
                            .lastAcceptedPenalty(150000)
                            .addAttemptsList(1, 1)
                            .addPenaltyList(3, 2)
                            .addProblemStateList(ACCEPTED, FIRST_ACCEPTED)
                            .build(),
                    entry(2, "c1")
                            .totalAccepted(1)
                            .totalPenalties(1)
                            .lastAcceptedPenalty(40000)
                            .addAttemptsList(1, 0)
                            .addPenaltyList(1, 0)
                            .addProblemStateList(FIRST_ACCEPTED, NOT_ACCEPTED)
                            .build());
        }

        @Test
        void pending_does_overwrite_not_accepted() {
            List<Submission> submissions = new ArrayList<>(baseSubmissions);
            submissions.add(createSubmission(4, 501, "c1", "p2", 100, Verdict.ACCEPTED));

            ScoreboardProcessResult result = process(params()
                    .contestFreezeTimesMap(contestFreezeTimesMap)
                    .programmingSubmissions(submissions));

            assertThat(result.getEntries()).containsExactly(
                    entry(1, "c2")
                            .totalAccepted(2)
                            .totalPenalties(5)
                            .lastAcceptedPenalty(150000)
                            .addAttemptsList(1, 1)
                            .addPenaltyList(3, 2)
                            .addProblemStateList(ACCEPTED, FIRST_ACCEPTED)
                            .build(),
                    entry(2, "c1")
                            .totalAccepted(1)
                            .totalPenalties(1)
                            .lastAcceptedPenalty(40000)
                            .addAttemptsList(1, 0)
                            .addPenaltyList(1, 0)
                            .addProblemStateList(FIRST_ACCEPTED, FROZEN)
                            .build());
        }

        @Test
        void pending_counts_on_freeze_time() {
            List<Submission> submissions = new ArrayList<>(baseSubmissions);
            submissions.add(createSubmission(4, 500, "c1", "p2", 100, Verdict.ACCEPTED));

            ScoreboardProcessResult result = process(params()
                    .contestFreezeTimesMap(contestFreezeTimesMap)
                    .programmingSubmissions(submissions));

            assertThat(result.getEntries()).containsExactly(
                    entry(1, "c2")
                            .totalAccepted(2)
                            .totalPenalties(5)
                            .lastAcceptedPenalty(150000)
                            .addAttemptsList(1, 1)
                            .addPenaltyList(3, 2)
                            .addProblemStateList(ACCEPTED, FIRST_ACCEPTED)
                            .build(),
                    entry(2, "c1")
                            .totalAccepted(1)
                            .totalPenalties(1)
                            .lastAcceptedPenalty(40000)
                            .addAttemptsList(1, 0)
                            .addPenaltyList(1, 0)
                            .addProblemStateList(FIRST_ACCEPTED, FROZEN)
                            .build());
        }
    }

    @Nested
    class IncrementalProcess {
        List<Submission> submissions = List.of(
                createSubmission(5, 100, "c1", "p1", 0, Verdict.WRONG_ANSWER),
                createSubmission(6, 200, "c2", "p1", 0, Verdict.WRONG_ANSWER),
                createSubmission(7, 300, "c1", "p1", 0, Verdict.WRONG_ANSWER),
                createSubmission(8, 400, "c1", "p1", 100, Verdict.ACCEPTED),
                createSubmission(9, 500, "c2", "p2", 100, Verdict.ACCEPTED),
                createSubmission(10, 600, "c2", "p1", 0, Verdict.PENDING),
                createSubmission(11, 700, "c1", "p2", 100, Verdict.ACCEPTED));

        Map<String, Set<ContestContestant>> contestContestantsMap = contestants(
                contestant("c1"),
                contestant("c2", Instant.ofEpochSecond(300)),
                contestant("c3"));

        IcpcScoreboardIncrementalContent incrementalContent = new IcpcScoreboardIncrementalContent.Builder()
                .lastSubmissionId(3)
                .putFirstToSolveSubmissionJids("p1", "JIDSX")
                .putLastAcceptedPenaltiesByContestantJid("c2", 0)
                .putLastAcceptedPenaltiesByContestantJid("c3", 90000)
                .putAttemptsMapsByContestantJid("c2", Map.of("p1", 0, "p2", 2))
                .putAttemptsMapsByContestantJid("c3", Map.of("p1", 1, "p2", 0))
                .putPenaltyMapsByContestantJid("c2", Map.of("p1", 0L, "p2", 3L))
                .putPenaltyMapsByContestantJid("c3", Map.of("p1", 3L, "p2", 0L))
                .putProblemStateMapsByContestantJid("c2", Map.of(
                        "p1", NOT_ACCEPTED,
                        "p2", NOT_ACCEPTED))
                .putProblemStateMapsByContestantJid("c3", Map.of(
                        "p1", ACCEPTED,
                        "p2", NOT_ACCEPTED))
                .build();

        @Test
        void empty_initial_incremental_content() {
            ScoreboardProcessResult result = process(params()
                    .contestContestantsMap(contestContestantsMap)
                    .programmingSubmissions(submissions));

            assertThat(result.getIncrementalContent()).isEqualTo(new IcpcScoreboardIncrementalContent.Builder()
                    .lastSubmissionId(9)
                    .putFirstToSolveSubmissionJids("p1", "JIDS8")
                    .putFirstToSolveSubmissionJids("p2", "JIDS9")
                    .putLastAcceptedPenaltiesByContestantJid("c1", 340000L)
                    .putLastAcceptedPenaltiesByContestantJid("c2", 200000L)
                    .putAttemptsMapsByContestantJid("c1", Map.of("p1", 3, "p2", 0))
                    .putAttemptsMapsByContestantJid("c2", Map.of("p1", 1, "p2", 1))
                    .putPenaltyMapsByContestantJid("c1", Map.of("p1", 6L, "p2", 0L))
                    .putPenaltyMapsByContestantJid("c2", Map.of("p1", 0L, "p2", 4L))
                    .putProblemStateMapsByContestantJid("c1", Map.of(
                            "p1", FIRST_ACCEPTED,
                            "p2", NOT_ACCEPTED))
                    .putProblemStateMapsByContestantJid("c2", Map.of(
                            "p1", NOT_ACCEPTED,
                            "p2", FIRST_ACCEPTED))
                    .build());
        }

        @Test
        void empty_new_submissions() {
            ScoreboardProcessResult result = process(params()
                    .incrementalContent(incrementalContent)
                    .contestContestantsMap(contestContestantsMap));

            assertThat(result.getIncrementalContent()).isEqualTo(new IcpcScoreboardIncrementalContent.Builder()
                    .from(incrementalContent)
                    .lastSubmissionId(3)
                    .build());
        }

        @Test
        void existing_incremental_content() {
            ScoreboardProcessResult result = process(params()
                    .incrementalContent(incrementalContent)
                    .contestContestantsMap(contestContestantsMap)
                    .programmingSubmissions(submissions));

            assertThat(result.getIncrementalContent()).isEqualTo(new IcpcScoreboardIncrementalContent.Builder()
                    .lastSubmissionId(9)
                    .putFirstToSolveSubmissionJids("p1", "JIDSX")
                    .putFirstToSolveSubmissionJids("p2", "JIDS9")
                    .putLastAcceptedPenaltiesByContestantJid("c1", 340000L)
                    .putLastAcceptedPenaltiesByContestantJid("c2", 200000L)
                    .putLastAcceptedPenaltiesByContestantJid("c3", 90000L)
                    .putAttemptsMapsByContestantJid("c1", Map.of("p1", 3, "p2", 0))
                    .putAttemptsMapsByContestantJid("c2", Map.of("p1", 1, "p2", 3))
                    .putAttemptsMapsByContestantJid("c3", Map.of("p1", 1, "p2", 0))
                    .putPenaltyMapsByContestantJid("c1", Map.of("p1", 6L, "p2", 0L))
                    .putPenaltyMapsByContestantJid("c2", Map.of("p1", 0L, "p2", 4L))
                    .putPenaltyMapsByContestantJid("c3", Map.of("p1", 3L, "p2", 0L))
                    .putProblemStateMapsByContestantJid("c1", Map.of(
                            "p1", ACCEPTED,
                            "p2", NOT_ACCEPTED))
                    .putProblemStateMapsByContestantJid("c2", Map.of(
                            "p1", NOT_ACCEPTED,
                            "p2", FIRST_ACCEPTED))
                    .putProblemStateMapsByContestantJid("c3", Map.of(
                            "p1", ACCEPTED,
                            "p2", NOT_ACCEPTED))
                    .build());
        }
    }

    private static ScoreboardProcessParams.Builder params() {
        return new ScoreboardProcessParams.Builder()
                .scoreboardState(new ScoreboardState.Builder()
                        .addProblemJids("p1", "p2")
                        .addProblemAliases("A", "B")
                        .build())
                .styleModuleConfig(new IcpcStyleModuleConfig.Builder().wrongSubmissionPenalty(1000).build())
                .contestContestantsMap(contestants(contestant("c1"), contestant("c2", Instant.ofEpochSecond(300))))
                .putContestBeginTimesMap(CONTEST_JID, Instant.ofEpochSecond(60))
                .putProblemScoringConfigsMap("p1", ScoringConfig.DEFAULT)
                .putProblemScoringConfigsMap("p2", ScoringConfig.DEFAULT)
                .profilesMap(profiles("c1", "c2", "c3"));
    }

    private static IcpcScoreboardEntry.Builder entry(int rank, String contestantJid) {
        return new IcpcScoreboardEntry.Builder()
                .rank(rank)
                .contestantJid(contestantJid)
                .contestantUsername(contestantJid)
                .contestantRating(0);
    }
}

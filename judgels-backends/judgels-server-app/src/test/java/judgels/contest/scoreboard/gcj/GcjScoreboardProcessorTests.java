package judgels.contest.scoreboard.gcj;

import static judgels.api.contest.scoreboard.GcjScoreboard.GcjScoreboardProblemState.ACCEPTED;
import static judgels.api.contest.scoreboard.GcjScoreboard.GcjScoreboardProblemState.FROZEN;
import static judgels.api.contest.scoreboard.GcjScoreboard.GcjScoreboardProblemState.NOT_ACCEPTED;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import judgels.api.contest.contestant.ContestContestant;
import judgels.api.contest.module.GcjStyleModuleConfig;
import judgels.api.contest.scoreboard.GcjScoreboard.GcjScoreboardEntry;
import judgels.api.contest.scoreboard.ScoreboardState;
import judgels.api.submission.programming.Submission;
import judgels.contest.scoreboard.BaseProgrammingScoreboardProcessorTests;
import judgels.contest.scoreboard.ScoreboardProcessParams;
import judgels.contest.scoreboard.ScoreboardProcessResult;
import judgels.grading.api.ScoringConfig;
import judgels.grading.api.Verdict;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class GcjScoreboardProcessorTests extends BaseProgrammingScoreboardProcessorTests {
    GcjScoreboardProcessorTests() {
        super(new GcjScoreboardProcessor());
    }

    @Test
    void time_calculation() {
        List<Submission> submissions = List.of(
                createSubmission(1, 300, "c1", "p1", 100, Verdict.ACCEPTED),
                createSubmission(2, 360, "c1", "p1", 0, Verdict.TIME_LIMIT_EXCEEDED),
                createSubmission(3, 400, "c1", "p2", 0, Verdict.TIME_LIMIT_EXCEEDED),
                createSubmission(4, 410, "c1", "p2", 100, Verdict.ACCEPTED),
                createSubmission(5, 900, "c2", "p1", 100, Verdict.ACCEPTED));

        ScoreboardProcessResult result = process(params().programmingSubmissions(submissions));

        assertThat(result.getEntries()).containsExactly(
                entry(1, "c1")
                        .totalPoints(11)
                        .totalPenalties(26)
                        .addAttemptsList(2, 2)
                        .addPenaltyList(4, 6)
                        .addProblemStateList(ACCEPTED, ACCEPTED)
                        .build(),
                entry(2, "c2")
                        .totalPoints(1)
                        .totalPenalties(10)
                        .addAttemptsList(1, 0)
                        .addPenaltyList(10, 0)
                        .addProblemStateList(ACCEPTED, NOT_ACCEPTED)
                        .build());
    }

    @Nested
    class ProblemOrdering {
        private List<Submission> submissions = List.of(
                createSubmission(1, 350, "c2", "p1", 100, Verdict.ACCEPTED),
                createSubmission(2, 400, "c1", "p2", 100, Verdict.ACCEPTED));

        @Test
        void base_case() {
            ScoreboardProcessResult result = process(params().programmingSubmissions(submissions));

            assertThat(result.getEntries()).containsExactly(
                    entry(1, "c1")
                            .totalPoints(10)
                            .totalPenalties(6)
                            .addAttemptsList(0, 1)
                            .addPenaltyList(0, 6)
                            .addProblemStateList(NOT_ACCEPTED, ACCEPTED)
                            .build(),
                    entry(2, "c2")
                            .totalPoints(1)
                            .totalPenalties(1)
                            .addAttemptsList(1, 0)
                            .addPenaltyList(1, 0)
                            .addProblemStateList(ACCEPTED, NOT_ACCEPTED)
                            .build());
        }

        @Test
        void reversed_case() {
            ScoreboardState state = new ScoreboardState.Builder()
                    .addProblemJids("p2", "p1")
                    .addProblemAliases("B", "A")
                    .problemPoints(List.of(10, 1))
                    .build();

            ScoreboardProcessResult result = process(params()
                    .scoreboardState(state)
                    .programmingSubmissions(submissions));

            assertThat(result.getEntries()).containsExactly(
                    entry(1, "c1")
                            .totalPoints(10)
                            .totalPenalties(6)
                            .addAttemptsList(1, 0)
                            .addPenaltyList(6, 0)
                            .addProblemStateList(ACCEPTED, NOT_ACCEPTED)
                            .build(),
                    entry(2, "c2")
                            .totalPoints(1)
                            .totalPenalties(1)
                            .addAttemptsList(0, 1)
                            .addPenaltyList(0, 1)
                            .addProblemStateList(NOT_ACCEPTED, ACCEPTED)
                            .build());
        }
    }

    @Nested
    class Sorting {
        @Test
        void points_over_penalty() {
            List<Submission> submissions = List.of(
                    createSubmission(1, 300, "c1", "p1", 100, Verdict.ACCEPTED),
                    createSubmission(2, 900, "c2", "p2", 100, Verdict.ACCEPTED));

            ScoreboardProcessResult result = process(params().programmingSubmissions(submissions));

            assertThat(result.getEntries()).containsExactly(
                    entry(1, "c2")
                            .totalPoints(10)
                            .totalPenalties(10)
                            .addAttemptsList(0, 1)
                            .addPenaltyList(0, 10)
                            .addProblemStateList(NOT_ACCEPTED, ACCEPTED)
                            .build(),
                    entry(2, "c1")
                            .totalPoints(1)
                            .totalPenalties(4)
                            .addAttemptsList(1, 0)
                            .addPenaltyList(4, 0)
                            .addProblemStateList(ACCEPTED, NOT_ACCEPTED)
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
                            .totalPoints(1)
                            .totalPenalties(10)
                            .addAttemptsList(1, 0)
                            .addPenaltyList(10, 0)
                            .addProblemStateList(ACCEPTED, NOT_ACCEPTED)
                            .build(),
                    entry(2, "c1")
                            .totalPoints(1)
                            .totalPenalties(14)
                            .addAttemptsList(1, 0)
                            .addPenaltyList(14, 0)
                            .addProblemStateList(ACCEPTED, NOT_ACCEPTED)
                            .build());
        }

        @Test
        void same_rank_if_equal() {
            List<Submission> submissions = List.of(
                    createSubmission(1, 660, "c1", "p1", 100, Verdict.ACCEPTED),
                    createSubmission(2, 900, "c2", "p1", 100, Verdict.ACCEPTED));

            ScoreboardProcessResult result = process(params()
                    .contestContestantsMap(contestants(
                            contestant("c1"),
                            contestant("c2", Instant.ofEpochSecond(300)),
                            contestant("c3")))
                    .programmingSubmissions(submissions));

            assertThat(result.getEntries()).containsExactly(
                    entry(1, "c1")
                            .totalPoints(1)
                            .totalPenalties(10)
                            .addAttemptsList(1, 0)
                            .addPenaltyList(10, 0)
                            .addProblemStateList(ACCEPTED, NOT_ACCEPTED)
                            .build(),
                    entry(1, "c2")
                            .totalPoints(1)
                            .totalPenalties(10)
                            .addAttemptsList(1, 0)
                            .addPenaltyList(10, 0)
                            .addProblemStateList(ACCEPTED, NOT_ACCEPTED)
                            .build(),
                    entry(3, "c3")
                            .totalPoints(0)
                            .totalPenalties(0)
                            .addAttemptsList(0, 0)
                            .addPenaltyList(0, 0)
                            .addProblemStateList(NOT_ACCEPTED, NOT_ACCEPTED)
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
                            .totalPoints(0)
                            .totalPenalties(0)
                            .addAttemptsList(1, 1)
                            .addPenaltyList(0, 0)
                            .addProblemStateList(NOT_ACCEPTED, NOT_ACCEPTED)
                            .build(),
                    entry(1, "c3")
                            .totalPoints(0)
                            .totalPenalties(0)
                            .addAttemptsList(0, 1)
                            .addPenaltyList(0, 0)
                            .addProblemStateList(NOT_ACCEPTED, NOT_ACCEPTED)
                            .build(),
                    entry(1, "c2")
                            .totalPoints(0)
                            .totalPenalties(0)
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
                            .totalPoints(11)
                            .totalPenalties(3)
                            .addAttemptsList(1, 1)
                            .addPenaltyList(3, 2)
                            .addProblemStateList(ACCEPTED, ACCEPTED)
                            .build(),
                    entry(2, "c1")
                            .totalPoints(1)
                            .totalPenalties(1)
                            .addAttemptsList(1, 0)
                            .addPenaltyList(1, 0)
                            .addProblemStateList(ACCEPTED, NOT_ACCEPTED)
                            .build());
        }

        @Test
        void pending_does_not_overwrite_accepted() {
            List<Submission> submissions = new ArrayList<>(baseSubmissions);
            submissions.add(createSubmission(4, 501, "c1", "p1", 100, Verdict.PENDING));

            ScoreboardProcessResult result = process(params()
                    .contestFreezeTimesMap(contestFreezeTimesMap)
                    .programmingSubmissions(submissions));

            assertThat(result.getEntries()).containsExactly(
                    entry(1, "c2")
                            .totalPoints(11)
                            .totalPenalties(3)
                            .addAttemptsList(1, 1)
                            .addPenaltyList(3, 2)
                            .addProblemStateList(ACCEPTED, ACCEPTED)
                            .build(),
                    entry(2, "c1")
                            .totalPoints(1)
                            .totalPenalties(1)
                            .addAttemptsList(1, 0)
                            .addPenaltyList(1, 0)
                            .addProblemStateList(ACCEPTED, NOT_ACCEPTED)
                            .build());
        }

        @Test
        void pending_does_overwrite_not_accepted() {
            List<Submission> submissions = new ArrayList<>(baseSubmissions);
            submissions.add(createSubmission(4, 501, "c1", "p2", 0, Verdict.PENDING));

            ScoreboardProcessResult result = process(params()
                    .contestFreezeTimesMap(contestFreezeTimesMap)
                    .programmingSubmissions(submissions));

            assertThat(result.getEntries()).containsExactly(
                    entry(1, "c2")
                            .totalPoints(11)
                            .totalPenalties(3)
                            .addAttemptsList(1, 1)
                            .addPenaltyList(3, 2)
                            .addProblemStateList(ACCEPTED, ACCEPTED)
                            .build(),
                    entry(2, "c1")
                            .totalPoints(1)
                            .totalPenalties(1)
                            .addAttemptsList(1, 0)
                            .addPenaltyList(1, 0)
                            .addProblemStateList(ACCEPTED, FROZEN)
                            .build());
        }

        @Test
        void pending_counts_on_freeze_time() {
            List<Submission> submissions = new ArrayList<>(baseSubmissions);
            submissions.add(createSubmission(4, 500, "c1", "p2", 0, Verdict.PENDING));

            ScoreboardProcessResult result = process(params()
                    .contestFreezeTimesMap(contestFreezeTimesMap)
                    .programmingSubmissions(submissions));

            assertThat(result.getEntries()).containsExactly(
                    entry(1, "c2")
                            .totalPoints(11)
                            .totalPenalties(3)
                            .addAttemptsList(1, 1)
                            .addPenaltyList(3, 2)
                            .addProblemStateList(ACCEPTED, ACCEPTED)
                            .build(),
                    entry(2, "c1")
                            .totalPoints(1)
                            .totalPenalties(1)
                            .addAttemptsList(1, 0)
                            .addPenaltyList(1, 0)
                            .addProblemStateList(ACCEPTED, FROZEN)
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

        GcjScoreboardIncrementalContent incrementalContent = new GcjScoreboardIncrementalContent.Builder()
                .lastSubmissionId(3)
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

            assertThat(result.getIncrementalContent()).isEqualTo(new GcjScoreboardIncrementalContent.Builder()
                    .lastSubmissionId(9)
                    .putAttemptsMapsByContestantJid("c1", Map.of("p1", 3, "p2", 0))
                    .putAttemptsMapsByContestantJid("c2", Map.of("p1", 1, "p2", 1))
                    .putPenaltyMapsByContestantJid("c1", Map.of("p1", 6L, "p2", 0L))
                    .putPenaltyMapsByContestantJid("c2", Map.of("p1", 0L, "p2", 4L))
                    .putProblemStateMapsByContestantJid("c1", Map.of(
                            "p1", ACCEPTED,
                            "p2", NOT_ACCEPTED))
                    .putProblemStateMapsByContestantJid("c2", Map.of(
                            "p1", NOT_ACCEPTED,
                            "p2", ACCEPTED))
                    .build());
        }

        @Test
        void empty_new_submissions() {
            ScoreboardProcessResult result = process(params()
                    .incrementalContent(incrementalContent)
                    .contestContestantsMap(contestContestantsMap));

            assertThat(result.getIncrementalContent()).isEqualTo(new GcjScoreboardIncrementalContent.Builder()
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

            assertThat(result.getIncrementalContent()).isEqualTo(new GcjScoreboardIncrementalContent.Builder()
                    .lastSubmissionId(9)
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
                            "p2", ACCEPTED))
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
                        .problemPoints(List.of(1, 10))
                        .build())
                .styleModuleConfig(new GcjStyleModuleConfig.Builder().wrongSubmissionPenalty(10).build())
                .contestContestantsMap(contestants(contestant("c1"), contestant("c2", Instant.ofEpochSecond(300))))
                .putContestBeginTimesMap(CONTEST_JID, Instant.ofEpochSecond(60))
                .putProblemScoringConfigsMap("p1", ScoringConfig.DEFAULT)
                .putProblemScoringConfigsMap("p2", ScoringConfig.DEFAULT)
                .profilesMap(profiles("c1", "c2", "c3"));
    }

    private static GcjScoreboardEntry.Builder entry(int rank, String contestantJid) {
        return new GcjScoreboardEntry.Builder()
                .rank(rank)
                .contestantJid(contestantJid)
                .contestantUsername(contestantJid)
                .contestantRating(0);
    }
}

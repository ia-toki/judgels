package judgels.contest.scoreboard.ioi;

import static java.util.Optional.empty;
import static java.util.Optional.of;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import judgels.api.contest.contestant.ContestContestant;
import judgels.api.contest.module.IoiStyleModuleConfig;
import judgels.api.contest.module.StyleModuleConfig;
import judgels.api.contest.scoreboard.IoiScoreboard;
import judgels.api.contest.scoreboard.IoiScoreboard.IoiScoreboardContent;
import judgels.api.contest.scoreboard.IoiScoreboard.IoiScoreboardEntry;
import judgels.api.contest.scoreboard.ScoreboardState;
import judgels.api.submission.programming.Submission;
import judgels.contest.scoreboard.BaseProgrammingScoreboardProcessorTests;
import judgels.contest.scoreboard.ScoreboardProcessParams;
import judgels.contest.scoreboard.ScoreboardProcessResult;
import judgels.grading.api.LanguageRestriction;
import judgels.grading.api.ScoringConfig;
import judgels.grading.api.ScoringRoundingMode;
import judgels.grading.api.Verdict;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class IoiScoreboardProcessorTests extends BaseProgrammingScoreboardProcessorTests {
    private static final IoiScoreboardProcessor PROCESSOR = new IoiScoreboardProcessor();
    private static final String PREVIOUS_CONTEST_JID = "JIDPREVC";

    IoiScoreboardProcessorTests() {
        super(PROCESSOR);
    }

    @Test
    void time_calculation() {
        List<Submission> submissions = List.of(
                createMilliSubmission(1, 20, "c2", "p1", 78, Verdict.TIME_LIMIT_EXCEEDED),
                createMilliSubmission(2, 20, "c1", "p2", 50, Verdict.OK),
                createMilliSubmission(3, 25, "c1", "p1", 0, Verdict.WRONG_ANSWER));

        ScoreboardProcessResult result = process(params().programmingSubmissions(submissions));

        assertThat(result.getEntries()).containsExactly(
                entry(1, "c2")
                        .addScores(of(78), empty())
                        .totalScores(78)
                        .lastAffectingPenalty(10)
                        .build(),
                entry(2, "c1")
                        .addScores(of(0), of(50))
                        .totalScores(50)
                        .lastAffectingPenalty(15)
                        .build());
    }

    @Test
    void frozen() {
        Map<String, Instant> contestFreezeTimesMap = Map.of(CONTEST_JID, Instant.ofEpochMilli(23));

        List<Submission> submissions = List.of(
                createMilliSubmission(1, 20, "c2", "p1", 78, Verdict.TIME_LIMIT_EXCEEDED),
                createMilliSubmission(2, 22, "c1", "p2", 50, Verdict.OK),
                createMilliSubmission(3, 25, "c1", "p2", 90, Verdict.WRONG_ANSWER));

        ScoreboardProcessResult result = process(params()
                .contestFreezeTimesMap(contestFreezeTimesMap)
                .programmingSubmissions(submissions));

        assertThat(result.getEntries()).containsExactly(
                entry(1, "c2")
                        .addScores(of(78), empty())
                        .totalScores(78)
                        .lastAffectingPenalty(10)
                        .build(),
                entry(2, "c1")
                        .addScores(empty(), of(50))
                        .totalScores(50)
                        .lastAffectingPenalty(17)
                        .build());
    }

    @Nested
    class UsingMaxScorePerSubtask {
        StyleModuleConfig styleModuleConfig = new IoiStyleModuleConfig.Builder()
                .usingMaxScorePerSubtask(true)
                .build();

        List<Submission> submissions = List.of(
                createMilliSubmission(5, 100, "c1", "p1", 0, Verdict.WRONG_ANSWER),
                createMilliSubmission(6, 200, "c2", "p1", 0, Verdict.WRONG_ANSWER),
                createMilliSubmission(7, 300, "c1", "p1", 60, Verdict.WRONG_ANSWER, 35, 25),
                createMilliSubmission(8, 350, "c1", "p1", 0, Verdict.COMPILATION_ERROR),
                createMilliSubmission(9, 400, "c1", "p1", 70, Verdict.WRONG_ANSWER, 30, 40),
                createMilliSubmission(10, 500, "c2", "p2", 95, Verdict.WRONG_ANSWER, 80, 15),
                createMilliSubmission(11, 600, "c2", "p1", 0, Verdict.PENDING),
                createMilliSubmission(12, 700, "c1", "p2", 15, Verdict.OK, 2, 13));

        IoiScoreboardIncrementalContent incrementalContent = new IoiScoreboardIncrementalContent.Builder()
                .lastSubmissionId(3)
                .putLastAffectingPenaltiesMapsByContestantJid("c1", Map.of(CONTEST_JID, 200L))
                .putScoresMapsByContestantJid("c1", Map.of("p1", empty(), "p2", of(15)))
                .putMaxScorePerSubtaskMapsByContestantJid(
                        "c1",
                        Map.of("p2", Map.of(1, 10.0, 2, 5.0)))
                .build();

        @Test
        void empty_initial_incremental_content() {
            ScoreboardProcessResult result = process(params()
                    .styleModuleConfig(styleModuleConfig)
                    .programmingSubmissions(submissions));

            assertThat(result.getEntries()).containsExactly(
                    entry(1, "c2")
                            .addScores(of(0), of(95))
                            .totalScores(95)
                            .lastAffectingPenalty(490)
                            .build(),
                    entry(2, "c1")
                            .addScores(of(75), of(15))
                            .totalScores(90)
                            .lastAffectingPenalty(695)
                            .build());

            assertThat(result.getIncrementalContent()).isEqualTo(new IoiScoreboardIncrementalContent.Builder()
                    .lastSubmissionId(10)
                    .putLastAffectingPenaltiesMapsByContestantJid("c1", Map.of(CONTEST_JID, 395L))
                    .putLastAffectingPenaltiesMapsByContestantJid("c2", Map.of(CONTEST_JID, 490L))
                    .putScoresMapsByContestantJid("c1", Map.of("p1", of(75), "p2", empty()))
                    .putScoresMapsByContestantJid("c2", Map.of("p1", of(0), "p2", of(95)))
                    .putMaxScorePerSubtaskMapsByContestantJid("c1", Map.of(
                            "p1", Map.of(1, 35.0, 2, 40.0),
                            "p2", Map.of()))
                    .putMaxScorePerSubtaskMapsByContestantJid("c2", Map.of(
                            "p1", Map.of(),
                            "p2", Map.of(1, 80.0, 2, 15.0)))
                    .build());
        }

        @Test
        void existing_incremental_content() {
            ScoreboardProcessResult result = process(params()
                    .incrementalContent(incrementalContent)
                    .styleModuleConfig(styleModuleConfig)
                    .programmingSubmissions(submissions));

            assertThat(result.getEntries()).containsExactly(
                    entry(1, "c1")
                            .addScores(of(75), of(23))
                            .totalScores(98)
                            .lastAffectingPenalty(695)
                            .build(),
                    entry(2, "c2")
                            .addScores(of(0), of(95))
                            .totalScores(95)
                            .lastAffectingPenalty(490)
                            .build());

            assertThat(result.getIncrementalContent()).isEqualTo(new IoiScoreboardIncrementalContent.Builder()
                    .lastSubmissionId(10)
                    .putLastAffectingPenaltiesMapsByContestantJid("c1", Map.of(CONTEST_JID, 395L))
                    .putLastAffectingPenaltiesMapsByContestantJid("c2", Map.of(CONTEST_JID, 490L))
                    .putScoresMapsByContestantJid("c1", Map.of("p1", of(75), "p2", of(15)))
                    .putScoresMapsByContestantJid("c2", Map.of("p1", of(0), "p2", of(95)))
                    .putMaxScorePerSubtaskMapsByContestantJid("c1", Map.of(
                            "p1", Map.of(1, 35.0, 2, 40.0),
                            "p2", Map.of(1, 10.0, 2, 5.0)))
                    .putMaxScorePerSubtaskMapsByContestantJid("c2", Map.of(
                            "p1", Map.of(),
                            "p2", Map.of(1, 80.0, 2, 15.0)))
                    .build());
        }

        @Test
        void different_rounding_modes() {
            ScoreboardProcessResult result = process(params()
                    .incrementalContent(new IoiScoreboardIncrementalContent.Builder()
                            .putScoresMapsByContestantJid("c1", Map.of("p1", empty(), "p2", empty()))
                            .putMaxScorePerSubtaskMapsByContestantJid("c1", Map.of(
                                    "p1", Map.of(1, 30.7),
                                    "p2", Map.of(1, 30.7)))
                            .build())
                    .styleModuleConfig(styleModuleConfig)
                    .problemScoringConfigsMap(Map.of(
                            "p1", ScoringConfig.DEFAULT,
                            "p2", new ScoringConfig.Builder().roundingMode(ScoringRoundingMode.FLOOR).build()))
                    .programmingSubmissions(List.of(
                            createMilliSubmission(1, 20, "c1", "p1", 20, Verdict.OK, 0, 20),
                            createMilliSubmission(2, 20, "c1", "p2", 20, Verdict.OK, 0, 20))));

            assertThat(result.getEntries()).contains(
                    entry(1, "c1")
                            .addScores(of(51), of(50))
                            .totalScores(101)
                            .lastAffectingPenalty(15)
                            .build());
        }
    }

    @Nested
    class ProblemOrdering {
        private List<Submission> submissions = List.of(
                createMilliSubmission(1, 20, "c2", "p1", 50, Verdict.TIME_LIMIT_EXCEEDED),
                createMilliSubmission(2, 20, "c1", "p2", 50, Verdict.OK));

        @Test
        void base_case() {
            ScoreboardProcessResult result = process(params().programmingSubmissions(submissions));

            assertThat(result.getEntries()).containsExactly(
                    entry(1, "c2")
                            .addScores(of(50), empty())
                            .totalScores(50)
                            .lastAffectingPenalty(10)
                            .build(),
                    entry(1, "c1")
                            .addScores(empty(), of(50))
                            .totalScores(50)
                            .lastAffectingPenalty(15)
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
                    entry(1, "c2")
                            .addScores(empty(), of(50))
                            .totalScores(50)
                            .lastAffectingPenalty(10)
                            .build(),
                    entry(1, "c1")
                            .addScores(of(50), empty())
                            .totalScores(50)
                            .lastAffectingPenalty(15)
                            .build());
        }
    }

    @Nested
    class LastAffectingPenalty {
        private ScoreboardState state = new ScoreboardState.Builder()
                .addProblemJids("p0", "p1", "p2")
                .addProblemAliases("X", "A", "B")
                .build();

        private Map<String, Set<ContestContestant>> contestContestantsMap = Map.of(
                PREVIOUS_CONTEST_JID, Set.of(contestant("c2")),
                CONTEST_JID, Set.of(contestant("c1"), contestant("c2", Instant.ofEpochMilli(10))));

        private Map<String, Instant> contestBeginTimesMap = Map.of(
                PREVIOUS_CONTEST_JID, Instant.ofEpochMilli(1),
                CONTEST_JID, Instant.ofEpochMilli(5));

        private Map<String, ScoringConfig> problemScoringConfigsMap = Map.of(
                "p0", ScoringConfig.DEFAULT,
                "p1", ScoringConfig.DEFAULT,
                "p2", ScoringConfig.DEFAULT);

        private List<Submission> submissions = List.of(
                new Submission.Builder()
                        .from(createMilliSubmission(0, 3, "c2", "p0", 50, Verdict.OK))
                        .containerJid(PREVIOUS_CONTEST_JID)
                        .build(),
                createMilliSubmission(1, 20, "c2", "p1", 50, Verdict.TIME_LIMIT_EXCEEDED),
                createMilliSubmission(2, 20, "c1", "p2", 100, Verdict.OK));

        @Test
        void sorted_without_last_affecting_penalty() {
            ScoreboardProcessResult result = process(params()
                    .scoreboardState(state)
                    .styleModuleConfig(new IoiStyleModuleConfig.Builder().usingLastAffectingPenalty(false).build())
                    .contestContestantsMap(contestContestantsMap)
                    .contestBeginTimesMap(contestBeginTimesMap)
                    .problemScoringConfigsMap(problemScoringConfigsMap)
                    .programmingSubmissions(submissions));

            assertThat(result.getEntries()).containsExactly(
                    entry(1, "c2")
                            .addScores(of(50), of(50), empty())
                            .totalScores(100)
                            .lastAffectingPenalty(12)
                            .build(),
                    entry(1, "c1")
                            .addScores(empty(), empty(), of(100))
                            .totalScores(100)
                            .lastAffectingPenalty(15)
                            .build());
        }

        @Test
        void sorted_with_last_affecting_penalty() {
            ScoreboardProcessResult result = process(params()
                    .scoreboardState(state)
                    .styleModuleConfig(new IoiStyleModuleConfig.Builder().usingLastAffectingPenalty(true).build())
                    .contestContestantsMap(contestContestantsMap)
                    .contestBeginTimesMap(contestBeginTimesMap)
                    .problemScoringConfigsMap(problemScoringConfigsMap)
                    .programmingSubmissions(submissions));

            assertThat(result.getEntries()).containsExactly(
                    entry(1, "c2")
                            .addScores(of(50), of(50), empty())
                            .totalScores(100)
                            .lastAffectingPenalty(12)
                            .build(),
                    entry(2, "c1")
                            .addScores(empty(), empty(), of(100))
                            .totalScores(100)
                            .lastAffectingPenalty(15)
                            .build());
        }
    }

    @Nested
    class IncrementalProcess {
        List<Submission> submissions = List.of(
                createMilliSubmission(5, 100, "c1", "p1", 0, Verdict.WRONG_ANSWER),
                createMilliSubmission(6, 200, "c2", "p1", 0, Verdict.WRONG_ANSWER),
                createMilliSubmission(7, 300, "c1", "p1", 20, Verdict.WRONG_ANSWER),
                createMilliSubmission(8, 400, "c1", "p1", 100, Verdict.ACCEPTED),
                createMilliSubmission(9, 500, "c2", "p2", 95, Verdict.WRONG_ANSWER),
                createMilliSubmission(10, 600, "c2", "p1", 0, Verdict.PENDING),
                createMilliSubmission(11, 700, "c1", "p2", 80, Verdict.OK));

        Map<String, Set<ContestContestant>> contestContestantsMap = contestants(
                contestant("c1"),
                contestant("c2", Instant.ofEpochMilli(300)),
                contestant("c3"));

        IoiScoreboardIncrementalContent incrementalContent = new IoiScoreboardIncrementalContent.Builder()
                .lastSubmissionId(3)
                .putLastAffectingPenaltiesMapsByContestantJid("c2", Map.of(CONTEST_JID, 75L))
                .putLastAffectingPenaltiesMapsByContestantJid("c3", Map.of(CONTEST_JID, 90L))
                .putScoresMapsByContestantJid("c2", Map.of("p1", empty(), "p2", of(90)))
                .putScoresMapsByContestantJid("c3", Map.of("p1", of(20), "p2", of(30)))
                .build();

        @Test
        void empty_initial_incremental_content() {
            ScoreboardProcessResult result = process(params()
                    .contestContestantsMap(contestContestantsMap)
                    .programmingSubmissions(submissions));

            assertThat(result.getIncrementalContent()).isEqualTo(new IoiScoreboardIncrementalContent.Builder()
                    .lastSubmissionId(9)
                    .putLastAffectingPenaltiesMapsByContestantJid("c1", Map.of(CONTEST_JID, 395L))
                    .putLastAffectingPenaltiesMapsByContestantJid("c2", Map.of(CONTEST_JID, 200L))
                    .putScoresMapsByContestantJid("c1", Map.of("p1", of(100), "p2", empty()))
                    .putScoresMapsByContestantJid("c2", Map.of("p1", of(0), "p2", of(95)))
                    .putMaxScorePerSubtaskMapsByContestantJid("c1", Map.of(
                            "p1", Map.of(),
                            "p2", Map.of()))
                    .putMaxScorePerSubtaskMapsByContestantJid("c2", Map.of(
                            "p1", Map.of(),
                            "p2", Map.of()))
                    .build());
        }

        @Test
        void empty_new_submissions() {
            ScoreboardProcessResult result = process(params()
                    .incrementalContent(incrementalContent)
                    .contestContestantsMap(contestContestantsMap));

            assertThat(result.getIncrementalContent()).isEqualTo(new IoiScoreboardIncrementalContent.Builder()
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

            assertThat(result.getIncrementalContent()).isEqualTo(new IoiScoreboardIncrementalContent.Builder()
                    .lastSubmissionId(9)
                    .putLastAffectingPenaltiesMapsByContestantJid("c1", Map.of(CONTEST_JID, 395L))
                    .putLastAffectingPenaltiesMapsByContestantJid("c2", Map.of(CONTEST_JID, 200L))
                    .putLastAffectingPenaltiesMapsByContestantJid("c3", Map.of(CONTEST_JID, 90L))
                    .putScoresMapsByContestantJid("c1", Map.of("p1", of(100), "p2", empty()))
                    .putScoresMapsByContestantJid("c2", Map.of("p1", of(0), "p2", of(95)))
                    .putScoresMapsByContestantJid("c3", Map.of("p1", of(20), "p2", of(30)))
                    .putMaxScorePerSubtaskMapsByContestantJid("c1", Map.of(
                            "p1", Map.of(),
                            "p2", Map.of()))
                    .putMaxScorePerSubtaskMapsByContestantJid("c2", Map.of(
                            "p1", Map.of(),
                            "p2", Map.of()))
                    .build());
        }
    }

    @Test
    void filter_problem_jids() {
        IoiScoreboard scoreboard = new IoiScoreboard.Builder()
                .state(new ScoreboardState.Builder()
                        .addProblemJids("p1", "p2", "p3", "p4")
                        .addProblemAliases("A", "B", "C", "D")
                        .build())
                .content(new IoiScoreboardContent.Builder()
                        .addEntries(
                                entry(1, "c1")
                                        .addScores(of(10), of(20), of(30), of(40))
                                        .totalScores(100)
                                        .lastAffectingPenalty(12)
                                        .build(),
                                entry(2, "c2")
                                        .addScores(of(10), of(10), of(30), of(20))
                                        .totalScores(70)
                                        .lastAffectingPenalty(12)
                                        .build(),
                                entry(2, "c3")
                                        .addScores(of(10), of(20), of(20), of(20))
                                        .totalScores(70)
                                        .lastAffectingPenalty(12)
                                        .build())
                        .build())
                .build();

        IoiScoreboard filteredScoreboard = new IoiScoreboard.Builder()
                .state(new ScoreboardState.Builder()
                        .addProblemJids("p1", "p3")
                        .addProblemAliases("A", "C")
                        .build())
                .content(new IoiScoreboardContent.Builder()
                        .addEntries(
                                entry(1, "c1")
                                        .addScores(of(10), of(30))
                                        .totalScores(40)
                                        .lastAffectingPenalty(12)
                                        .build(),
                                entry(1, "c2")
                                        .addScores(of(10), of(30))
                                        .totalScores(40)
                                        .lastAffectingPenalty(12)
                                        .build(),
                                entry(3, "c3")
                                        .addScores(of(10), of(20))
                                        .totalScores(30)
                                        .lastAffectingPenalty(12)
                                        .build())
                        .build())
                .build();

        IoiStyleModuleConfig config = new IoiStyleModuleConfig.Builder()
                .gradingLanguageRestriction(LanguageRestriction.noRestriction())
                .build();
        assertThat(PROCESSOR.filterProblemJids(scoreboard, Set.of("p1", "p3"), config))
                .isEqualTo(filteredScoreboard);
    }

    private static ScoreboardProcessParams.Builder params() {
        return new ScoreboardProcessParams.Builder()
                .scoreboardState(new ScoreboardState.Builder()
                        .addProblemJids("p1", "p2")
                        .addProblemAliases("A", "B")
                        .build())
                .styleModuleConfig(new IoiStyleModuleConfig.Builder().build())
                .contestContestantsMap(contestants(contestant("c1"), contestant("c2", Instant.ofEpochMilli(10))))
                .putContestBeginTimesMap(CONTEST_JID, Instant.ofEpochMilli(5))
                .putProblemScoringConfigsMap("p1", ScoringConfig.DEFAULT)
                .putProblemScoringConfigsMap("p2", ScoringConfig.DEFAULT)
                .profilesMap(profiles("c1", "c2", "c3"));
    }

    private static IoiScoreboardEntry.Builder entry(int rank, String contestantJid) {
        return new IoiScoreboardEntry.Builder()
                .rank(rank)
                .contestantJid(contestantJid)
                .contestantUsername(contestantJid)
                .contestantRating(0);
    }
}

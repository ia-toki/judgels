package judgels.grading.engines.batch;

import static judgels.grading.api.SandboxExecutionStatus.TIMED_OUT;
import static judgels.grading.api.Verdict.ACCEPTED;
import static judgels.grading.api.Verdict.OK;
import static judgels.grading.api.Verdict.SKIPPED;
import static judgels.grading.api.Verdict.TIME_LIMIT_EXCEEDED;
import static judgels.grading.api.Verdict.WRONG_ANSWER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import judgels.grading.api.GradingException;
import judgels.grading.api.GradingResultDetails;
import judgels.grading.api.PreparationException;
import judgels.grading.api.ScoringException;
import judgels.grading.api.TestCase;
import judgels.grading.api.TestGroup;
import judgels.grading.engines.BaseBlackboxGradingEngineIntegrationTests;
import org.junit.jupiter.api.Test;

class BatchWithSubtasksGradingEngineIntegrationTests extends BaseBlackboxGradingEngineIntegrationTests {
    private static final BatchWithSubtasksGradingEngine ENGINE = new BatchWithSubtasksGradingEngine();
    private static final BatchWithSubtasksGradingConfig CONFIG = new BatchWithSubtasksGradingConfig.Builder()
            .from(ENGINE.createDefaultConfig())
            .testData(List.of(
                    TestGroup.of(0, List.of(
                            TestCase.of("sample_1.in", "sample_1.out", Set.of(0, 1, 2)),
                            TestCase.of("sample_2.in", "sample_2.out", Set.of(0, 1, 2)),
                            TestCase.of("sample_3.in", "sample_3.out", Set.of(0, 2)))),
                    TestGroup.of(1, List.of(
                            TestCase.of("1_1.in", "1_1.out", Set.of(1, 2)),
                            TestCase.of("1_2.in", "1_2.out", Set.of(1, 2)))),
                    TestGroup.of(2, List.of(
                            TestCase.of("2_1.in", "2_1.out", Set.of(2)),
                            TestCase.of("2_2.in", "2_2.out", Set.of(2)),
                            TestCase.of("2_3.in", "2_3.out", Set.of(2))))))
            .subtaskPoints(List.of(30, 70))
            .build();

    BatchWithSubtasksGradingEngineIntegrationTests() {
        super("batch", ENGINE);
    }

    @Test
    void ac() throws GradingException {
        addSourceFile("source", "aplusb-AC.cpp");
        assertResult(
                CONFIG,
                ACCEPTED,
                100,
                List.of(
                        testGroupResult(
                                0,
                                testCaseResult(ACCEPTED, "*", 0, 1, 2),
                                testCaseResult(ACCEPTED, "*", 0, 1, 2),
                                testCaseResult(ACCEPTED, "*", 0, 2)),
                        testGroupResult(
                                1,
                                testCaseResult(ACCEPTED, "*", 1, 2),
                                testCaseResult(ACCEPTED, "*", 1, 2)),
                        testGroupResult(
                                2,
                                testCaseResult(ACCEPTED, "*", 2),
                                testCaseResult(ACCEPTED, "*", 2),
                                testCaseResult(ACCEPTED, "*", 2))),
                List.of(
                        subtaskResult(1, ACCEPTED, 30),
                        subtaskResult(2, ACCEPTED, 70)));
    }

    @Test
    void wa_30() throws GradingException {
        addSourceFile("source", "aplusb-WA-at-2_3.cpp");
        assertResult(
                CONFIG,
                WRONG_ANSWER,
                30,
                List.of(
                        testGroupResult(
                                0,
                                testCaseResult(ACCEPTED, "*", 0, 1, 2),
                                testCaseResult(ACCEPTED, "*", 0, 1, 2),
                                testCaseResult(ACCEPTED, "*", 0, 2)),
                        testGroupResult(
                                1,
                                testCaseResult(ACCEPTED, "*", 1, 2),
                                testCaseResult(ACCEPTED, "*", 1, 2)),
                        testGroupResult(
                                2,
                                testCaseResult(ACCEPTED, "*", 2),
                                testCaseResult(ACCEPTED, "*", 2),
                                testCaseResult(WRONG_ANSWER, "X", 2))),
                List.of(
                        subtaskResult(1, ACCEPTED, 30),
                        subtaskResult(2, WRONG_ANSWER, 0)));
    }

    @Test
    void wa_30_at_sample() throws GradingException {
        addSourceFile("source", "aplusb-WA-at-sample_3.cpp");
        assertResult(
                CONFIG,
                WRONG_ANSWER,
                30,
                List.of(
                        testGroupResult(
                                0,
                                testCaseResult(ACCEPTED, "*", 0, 1, 2),
                                testCaseResult(ACCEPTED, "*", 0, 1, 2),
                                testCaseResult(WRONG_ANSWER, "X", 0, 2)),
                        testGroupResult(
                                1,
                                testCaseResult(ACCEPTED, "*", 1, 2),
                                testCaseResult(ACCEPTED, "*", 1, 2)),
                        testGroupResult(
                                2,
                                testCaseResult(SKIPPED, "?", Optional.empty(), 2),
                                testCaseResult(SKIPPED, "?", Optional.empty(), 2),
                                testCaseResult(SKIPPED, "?", Optional.empty(), 2))),
                List.of(
                        subtaskResult(1, ACCEPTED, 30),
                        subtaskResult(2, WRONG_ANSWER, 0)));
    }

    @Test
    void tle_30() throws GradingException {
        addSourceFile("source", "aplusb-TLE-at-2_3.cpp");
        assertResult(
                CONFIG,
                TIME_LIMIT_EXCEEDED,
                30,
                List.of(
                        testGroupResult(
                                0,
                                testCaseResult(ACCEPTED, "*", 0, 1, 2),
                                testCaseResult(ACCEPTED, "*", 0, 1, 2),
                                testCaseResult(ACCEPTED, "*", 0, 2)),
                        testGroupResult(
                                1,
                                testCaseResult(ACCEPTED, "*", 1, 2),
                                testCaseResult(ACCEPTED, "*", 1, 2)),
                        testGroupResult(
                                2,
                                testCaseResult(ACCEPTED, "*", 2),
                                testCaseResult(ACCEPTED, "*", 2),
                                testCaseResult(TIME_LIMIT_EXCEEDED, "X", Optional.of(TIMED_OUT),  2))),
                List.of(
                        subtaskResult(1, ACCEPTED, 30),
                        subtaskResult(2, TIME_LIMIT_EXCEEDED, 0)));
    }

    @Test
    void wa_0() throws GradingException {
        addSourceFile("source", "aplusb-WA-at-1_1.cpp");
        assertResult(
                CONFIG,
                WRONG_ANSWER,
                0,
                List.of(
                        testGroupResult(
                                0,
                                testCaseResult(ACCEPTED, "*", 0, 1, 2),
                                testCaseResult(ACCEPTED, "*", 0, 1, 2),
                                testCaseResult(ACCEPTED, "*", 0, 2)),
                        testGroupResult(
                                1,
                                testCaseResult(WRONG_ANSWER, "X", 1, 2),
                                testCaseResult(SKIPPED, "?", Optional.empty(), 1, 2)),
                        testGroupResult(
                                2,
                                testCaseResult(SKIPPED, "?", Optional.empty(), 2),
                                testCaseResult(SKIPPED, "?", Optional.empty(), 2),
                                testCaseResult(SKIPPED, "?", Optional.empty(), 2))),
                List.of(
                        subtaskResult(1, WRONG_ANSWER, 0),
                        subtaskResult(2, WRONG_ANSWER, 0)));
    }

    @Test
    void ac_with_custom_scorer() throws GradingException {
        addSourceFile("source", "aplusb-AC-scorer.cpp");
        assertResult(
                new BatchWithSubtasksGradingConfig.Builder().from(CONFIG).customScorer("scorer-binary.cpp").build(),
                ACCEPTED,
                100,
                List.of(
                        testGroupResult(
                                0,
                                testCaseResult(ACCEPTED, "*", 0, 1, 2),
                                testCaseResult(ACCEPTED, "*", 0, 1, 2),
                                testCaseResult(ACCEPTED, "*", 0, 2)),
                        testGroupResult(
                                1,
                                testCaseResult(ACCEPTED, "*", 1, 2),
                                testCaseResult(ACCEPTED, "*", 1, 2)),
                        testGroupResult(
                                2,
                                testCaseResult(ACCEPTED, "*", 2),
                                testCaseResult(ACCEPTED, "*", 2),
                                testCaseResult(ACCEPTED, "*", 2))),
                List.of(
                        subtaskResult(1, ACCEPTED, 30),
                        subtaskResult(2, ACCEPTED, 70)));
    }

    @Test
    void ok_minimum_score_with_custom_scorer() throws GradingException {
        addSourceFile("source", "aplusb-WA-at-2_3.cpp");
        assertResult(
                new BatchWithSubtasksGradingConfig.Builder().from(CONFIG)
                        .customScorer("scorer-nonbinary-OK10.cpp").build(),
                OK,
                40,
                List.of(
                        testGroupResult(
                                0,
                                testCaseResult(ACCEPTED, "*", 0, 1, 2),
                                testCaseResult(ACCEPTED, "*", 0, 1, 2),
                                testCaseResult(ACCEPTED, "*", 0, 2)),
                        testGroupResult(
                                1,
                                testCaseResult(ACCEPTED, "*", 1, 2),
                                testCaseResult(ACCEPTED, "*", 1, 2)),
                        testGroupResult(
                                2,
                                testCaseResult(ACCEPTED, "*", 2),
                                testCaseResult(ACCEPTED, "*", 2),
                                testCaseResult(OK, "10", 2))),
                List.of(
                        subtaskResult(1, ACCEPTED, 30),
                        subtaskResult(2, OK, 10)));
    }

    @Test
    void wa_30_with_custom_scorer() throws GradingException {
        addSourceFile("source", "aplusb-WA-at-2_3.cpp");
        assertResult(
                new BatchWithSubtasksGradingConfig.Builder().from(CONFIG).customScorer("scorer-binary.cpp").build(),
                WRONG_ANSWER,
                30,
                List.of(
                        testGroupResult(
                                0,
                                testCaseResult(ACCEPTED, "*", 0, 1, 2),
                                testCaseResult(ACCEPTED, "*", 0, 1, 2),
                                testCaseResult(ACCEPTED, "*", 0, 2)),
                        testGroupResult(
                                1,
                                testCaseResult(ACCEPTED, "*", 1, 2),
                                testCaseResult(ACCEPTED, "*", 1, 2)),
                        testGroupResult(
                                2,
                                testCaseResult(ACCEPTED, "*", 2),
                                testCaseResult(ACCEPTED, "*", 2),
                                testCaseResult(WRONG_ANSWER, "X", 2))),
                List.of(
                        subtaskResult(1, ACCEPTED, 30),
                        subtaskResult(2, WRONG_ANSWER, 0)));
    }

    @Test
    void subtask_ids_are_sorted() throws GradingException {
        addSourceFile("source", "aplusb-AC.cpp");

        BatchWithSubtasksGradingConfig config = new BatchWithSubtasksGradingConfig.Builder()
                .from(CONFIG)
                .testData(List.of(
                        TestGroup.of(0, List.of(
                                TestCase.of("sample_1.in", "sample_1.out", new LinkedHashSet<>(List.of(2, 0, 1)))))))
                .build();

        GradingResultDetails details = getDetails(runEngine(config));
        assertThat(details.getTestDataResults().get(0).getTestCaseResults().get(0).getSubtaskIds())
                .containsExactly(0, 1, 2);
    }

    @Test
    void err_because_custom_scorer_ce() {
        addSourceFile("source", "aplusb-AC-scorer.cpp");
        BatchWithSubtasksGradingConfig config =
                new BatchWithSubtasksGradingConfig.Builder().from(CONFIG).customScorer("scorer-CE.cpp").build();

        assertThatThrownBy(() -> runEngine(config))
                .isInstanceOf(PreparationException.class)
                .hasMessageContaining("fabs");
    }

    @Test
    void err_because_custom_scorer_rte() {
        addSourceFile("source", "aplusb-AC-scorer.cpp");
        BatchWithSubtasksGradingConfig config =
                new BatchWithSubtasksGradingConfig.Builder().from(CONFIG).customScorer("scorer-RTE.cpp").build();

        assertThatThrownBy(() -> runEngine(config))
                .isInstanceOf(ScoringException.class);
    }

    @Test
    void err_because_custom_scorer_outputs_unknown_format() {
        addSourceFile("source", "aplusb-AC-scorer.cpp");
        BatchWithSubtasksGradingConfig config =
                new BatchWithSubtasksGradingConfig.Builder().from(CONFIG).customScorer("scorer-WA.cpp").build();

        assertThatThrownBy(() -> runEngine(config))
                .isInstanceOf(ScoringException.class)
                .hasMessageContaining("Unknown verdict");
    }
}

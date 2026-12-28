package judgels.grading.engines.functional;

import static judgels.grading.api.Verdict.ACCEPTED;
import static judgels.grading.api.Verdict.SKIPPED;
import static judgels.grading.api.Verdict.WRONG_ANSWER;

import com.google.common.collect.ImmutableSet;
import java.util.List;
import java.util.Optional;
import judgels.grading.api.GradingException;
import judgels.grading.api.TestCase;
import judgels.grading.api.TestGroup;
import judgels.grading.engines.BaseBlackboxGradingEngineIntegrationTests;
import judgels.grading.languages.java.JavaGradingLanguage;
import org.junit.jupiter.api.Test;

class FunctionalWithSubtasksGradingEngineJavaIntegrationTests extends BaseBlackboxGradingEngineIntegrationTests {
    private static final FunctionalWithSubtasksGradingEngine ENGINE = new FunctionalWithSubtasksGradingEngine();
    private static final FunctionalWithSubtasksGradingConfig CONFIG = new FunctionalWithSubtasksGradingConfig.Builder()
            .from(ENGINE.createDefaultConfig())
            .testData(List.of(
                    TestGroup.of(0, List.of(
                            TestCase.of("sample_1.in", "sample_1.out", ImmutableSet.of(0, 1, 2)),
                            TestCase.of("sample_2.in", "sample_2.out", ImmutableSet.of(0, 1, 2)),
                            TestCase.of("sample_3.in", "sample_3.out", ImmutableSet.of(0, 2)))),
                    TestGroup.of(1, List.of(
                            TestCase.of("1_1.in", "1_1.out", ImmutableSet.of(1, 2)),
                            TestCase.of("1_2.in", "1_2.out", ImmutableSet.of(1, 2)))),
                    TestGroup.of(2, List.of(
                            TestCase.of("2_1.in", "2_1.out", ImmutableSet.of(2)),
                            TestCase.of("2_2.in", "2_2.out", ImmutableSet.of(2)),
                            TestCase.of("2_3.in", "2_3.out", ImmutableSet.of(2))))))
            .subtaskPoints(List.of(30, 70))
            .build();

    FunctionalWithSubtasksGradingEngineJavaIntegrationTests() {
        super("functional", ENGINE);
    }

    @Test
    void ac() throws GradingException {
        setCustomSources(new JavaGradingLanguage(), "java-ac");

        addSourceFile("encoder", "encoder.java");
        addSourceFile("decoder", "decoder.java");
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
        setCustomSources(new JavaGradingLanguage(), "java-wa");

        addSourceFile("encoder", "encoder.java");
        addSourceFile("decoder", "decoder.java");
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
                                testCaseResult(WRONG_ANSWER, "X", 2),
                                testCaseResult(SKIPPED, "?", Optional.empty(), 2),
                                testCaseResult(SKIPPED, "?", Optional.empty(), 2))),
                List.of(
                        subtaskResult(1, ACCEPTED, 30),
                        subtaskResult(2, WRONG_ANSWER, 0)));
    }

    @Test
    void wa_30_with_custom_scorer() throws GradingException {
        setCustomSources(new JavaGradingLanguage(), "java-ac");

        addSourceFile("encoder", "encoder.java");
        addSourceFile("decoder", "decoder.java");
        assertResult(
                new FunctionalWithSubtasksGradingConfig.Builder().from(CONFIG)
                        .customScorer("scorer-binary.cpp").build(),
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
                                testCaseResult(WRONG_ANSWER, "X", 2),
                                testCaseResult(SKIPPED, "?", Optional.empty(), 2),
                                testCaseResult(SKIPPED, "?", Optional.empty(), 2))),
                List.of(
                        subtaskResult(1, ACCEPTED, 30),
                        subtaskResult(2, WRONG_ANSWER, 0)));
    }
}

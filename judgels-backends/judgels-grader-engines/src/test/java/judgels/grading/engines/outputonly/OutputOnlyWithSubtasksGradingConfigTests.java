package judgels.grading.engines.outputonly;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import judgels.grading.api.TestCase;
import judgels.grading.api.TestGroup;
import judgels.grading.engines.BaseGradingConfigTests;
import org.junit.jupiter.api.Test;

class OutputOnlyWithSubtasksGradingConfigTests extends BaseGradingConfigTests {
    @Test
    void config_deserializes_and_serializes() throws IOException {
        OutputOnlyWithSubtasksGradingConfig config = new OutputOnlyWithSubtasksGradingConfig.Builder()
                .addTestData(
                        TestGroup.of(0, List.of(
                                TestCase.of("tc1.in", "tc1.out", Set.of(0, 1, 2)))),
                        TestGroup.of(1, List.of(
                                TestCase.of("tc1.in", "tc1.out", Set.of(1, 2)))),
                        TestGroup.of(2, List.of(
                                TestCase.of("tc2.in", "tc2.out", Set.of(2)),
                                TestCase.of("tc3.in", "tc3.out", Set.of(2)))))
                .addSubtaskPoints(30, 70)
                .customScorer("helper.cpp")
                .build();

        assertConfig("outputonly-with-subtasks", OutputOnlyWithSubtasksGradingConfig.class, config);
    }
}

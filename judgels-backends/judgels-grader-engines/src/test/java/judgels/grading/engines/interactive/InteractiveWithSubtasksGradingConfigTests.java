package judgels.grading.engines.interactive;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import judgels.grading.api.TestCase;
import judgels.grading.api.TestGroup;
import judgels.grading.engines.BaseGradingConfigTests;
import org.junit.jupiter.api.Test;

class InteractiveWithSubtasksGradingConfigTests extends BaseGradingConfigTests {
    @Test
    void config_deserializes_and_serializes() throws IOException {
        InteractiveWithSubtasksGradingConfig config = new InteractiveWithSubtasksGradingConfig.Builder()
                .timeLimit(2000)
                .memoryLimit(65536)
                .addTestData(
                        TestGroup.of(0, List.of(
                                TestCase.of("tc1.in", "", Set.of(0, 1, 2)))),
                        TestGroup.of(1, List.of(
                                TestCase.of("tc1.in", "", Set.of(1, 2)))),
                        TestGroup.of(2, List.of(
                                TestCase.of("tc2.in", "", Set.of(2)),
                                TestCase.of("tc3.in", "", Set.of(2)))))
                .addSubtaskPoints(30, 70)
                .communicator("helper.cpp")
                .build();

        assertConfig("interactive-with-subtasks", InteractiveWithSubtasksGradingConfig.class, config);
    }
}

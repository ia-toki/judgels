package judgels.grading.engines.interactive;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import judgels.grading.api.TestCase;
import judgels.grading.api.TestGroup;
import judgels.grading.engines.BaseGradingConfigTests;
import org.junit.jupiter.api.Test;

class InteractiveGradingConfigTests extends BaseGradingConfigTests {
    @Test
    void config_deserializes_and_serializes() throws IOException {
        InteractiveGradingConfig config = new InteractiveGradingConfig.Builder()
                .timeLimit(2000)
                .memoryLimit(65536)
                .addTestData(
                        TestGroup.of(0, List.of(TestCase.of("tc1.in", "", Set.of(0)))),
                        TestGroup.of(-1, List.of(
                                TestCase.of("tc2.in", "", Set.of(-1)),
                                TestCase.of("tc3.in", "", Set.of(-1)))))
                .communicator("helper.cpp")
                .build();

        assertConfig("interactive", InteractiveGradingConfig.class, config);
    }
}

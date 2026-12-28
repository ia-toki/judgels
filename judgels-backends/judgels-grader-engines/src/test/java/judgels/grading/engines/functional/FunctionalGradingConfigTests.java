package judgels.grading.engines.functional;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import judgels.grading.api.TestCase;
import judgels.grading.api.TestGroup;
import judgels.grading.engines.BaseGradingConfigTests;
import org.junit.jupiter.api.Test;

class FunctionalGradingConfigTests extends BaseGradingConfigTests {
    @Test
    void config_deserializes_and_serializes() throws IOException {
        FunctionalGradingConfig config = new FunctionalGradingConfig.Builder()
                .timeLimit(2000)
                .memoryLimit(65536)
                .addTestData(
                        TestGroup.of(0, List.of(TestCase.of("tc1.in", "tc1.out", Set.of(0)))),
                        TestGroup.of(-1, List.of(
                                TestCase.of("tc2.in", "tc2.out", Set.of(-1)),
                                TestCase.of("tc3.in", "tc3.out", Set.of(-1)))))
                .addSourceFileFieldKeys("encoder", "decoder")
                .build();

        assertConfig("functional", FunctionalGradingConfig.class, config);
    }
}

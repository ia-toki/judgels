package judgels.grading.engines.functional;

import static judgels.grading.api.Verdict.COMPILATION_ERROR;
import static org.assertj.core.api.Assertions.assertThat;

import judgels.grading.api.GradingException;
import judgels.grading.api.GradingResult;
import org.junit.jupiter.api.Test;

class FunctionalGradingEngineIntegrationTests extends BaseFunctionalGradingEngineIntegrationTests {
    @Override
    void addAcSources() {
        addSourceFile("encoder", "encoder-AC.cpp");
        addSourceFile("decoder", "decoder-AC.cpp");
    }

    @Override
    void addWaSources() {
        addSourceFile("encoder", "encoder-AC.cpp");
        addSourceFile("decoder", "decoder-WA.cpp");
    }

    @Override
    void addCeSources() {
        addSourceFile("encoder", "encoder-CE.cpp");
        addSourceFile("decoder", "decoder-AC.cpp");
    }

    @Override
    String getCeFilename() {
        return "encoder-CE.cpp";
    }

    @Test
    void ce_duplicate_symbol() throws GradingException {
        addSourceFile("encoder", "encoder-CE-duplicate-symbol.cpp");
        addSourceFile("decoder", "decoder-AC.cpp");

        GradingResult result = runEngine(CONFIG);
        assertThat(result.getVerdict()).isEqualTo(COMPILATION_ERROR);
        assertThat(result.getScore()).isEqualTo(0);

        // implementation-dependent; removed for now
        // GradingResultDetails details = getDetails(result);
        // assertThat(details.getCompilationOutputs().get("source")).contains("duplicate symbol");
    }
}

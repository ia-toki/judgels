package judgels.grading.engines.functional;

class FunctionalWithSubtasksGradingEngineIntegrationTests
        extends BaseFunctionalWithSubtasksGradingEngineIntegrationTests {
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
}

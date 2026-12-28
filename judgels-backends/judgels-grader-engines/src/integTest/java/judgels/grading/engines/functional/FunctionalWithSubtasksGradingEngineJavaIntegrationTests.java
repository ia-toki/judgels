package judgels.grading.engines.functional;

import judgels.grading.languages.java.JavaGradingLanguage;

class FunctionalWithSubtasksGradingEngineJavaIntegrationTests
        extends BaseFunctionalWithSubtasksGradingEngineIntegrationTests {
    @Override
    void addAcSources() {
        addJavaSources("java-ac");
    }

    @Override
    void addWaSources() {
        addJavaSources("java-wa");
    }

    private void addJavaSources(String sourceDirSuffix) {
        setCustomSources(new JavaGradingLanguage(), sourceDirSuffix);
        addSourceFile("encoder", "encoder.java");
        addSourceFile("decoder", "decoder.java");
    }
}

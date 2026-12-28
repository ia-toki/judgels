package judgels.grading.engines.functional;

import judgels.grading.languages.java.JavaGradingLanguage;

class FunctionalGradingEngineJavaIntegrationTests extends BaseFunctionalGradingEngineIntegrationTests {
    @Override
    void addAcSources() {
        addJavaSources("java-ac");
    }

    @Override
    void addWaSources() {
        addJavaSources("java-wa");
    }

    @Override
    void addCeSources() {
        addJavaSources("java-ce");
    }

    @Override
    String getCeFilename() {
        return "encoder.java";
    }

    private void addJavaSources(String sourceDirSuffix) {
        setCustomSources(new JavaGradingLanguage(), sourceDirSuffix);
        addSourceFile("encoder", "encoder.java");
        addSourceFile("decoder", "decoder.java");
    }
}

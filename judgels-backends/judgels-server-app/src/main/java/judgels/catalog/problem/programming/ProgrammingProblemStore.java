package judgels.catalog.problem.programming;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.inject.Inject;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import judgels.api.catalog.problem.programming.ProblemSubmissionConfig;
import judgels.catalog.problem.BaseProblemStore;
import judgels.catalog.problem.ProblemFs;
import judgels.catalog.problem.ProblemGit;
import judgels.core.fs.FileInfo;
import judgels.core.fs.FileSystem;
import judgels.core.git.Git;
import judgels.grading.api.GradingConfig;
import judgels.grading.api.LanguageRestriction;
import judgels.grading.api.ScoringConfig;
import judgels.grading.engines.GradingEngineRegistry;

public final class ProgrammingProblemStore extends BaseProblemStore {
    @Inject
    public ProgrammingProblemStore(
            ObjectMapper mapper,
            @ProblemFs FileSystem problemFs,
            @ProblemGit Git problemGit) {

        super(mapper, problemFs, problemGit);
    }

    public void initProgrammingProblem(String problemJid, String gradingEngine) {
        problemFs.createDirectory(getGradingDirPath(null, problemJid));

        problemFs.createDirectory(getGradingTestDataDirPath(null, problemJid));
        problemFs.createFile(getGradingTestDataDirPath(null, problemJid).resolve(".gitkeep"));

        problemFs.createDirectory(getGradingHelpersDirPath(null, problemJid));
        problemFs.createFile(getGradingHelpersDirPath(null, problemJid).resolve(".gitkeep"));

        problemFs.writeToFile(getGradingEngineFilePath(null, problemJid), gradingEngine);
        problemFs.writeToFile(getLanguageRestrictionFilePath(null, problemJid), writeObj(LanguageRestriction.noRestriction()));

        GradingConfig config = GradingEngineRegistry.getInstance().get(gradingEngine).createDefaultConfig();
        problemFs.writeToFile(getGradingConfigFilePath(null, problemJid), writeObj(config));

        updateGradingLastUpdateTime(null, problemJid);
    }

    public Instant getGradingLastUpdateTime(String userJid, String problemJid) {
        String lastUpdateTime = problemFs.readFromFile(getGradingLastUpdateTimeFilePath(userJid, problemJid));
        return Instant.ofEpochMilli(Long.parseLong(lastUpdateTime));
    }

    public GradingConfig getGradingConfig(String userJid, String problemJid) {
        String gradingEngine = problemFs.readFromFile(getGradingEngineFilePath(userJid, problemJid));
        String gradingConfig = problemFs.readFromFile(getGradingConfigFilePath(userJid, problemJid));

        try {
            return GradingEngineRegistry.getInstance().get(gradingEngine).parseConfig(mapper, gradingConfig);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public void updateGradingConfig(String userJid, String problemJid, GradingConfig gradingConfig) {
        createUserCloneIfNotExists(userJid, problemJid);

        problemFs.writeToFile(getGradingConfigFilePath(userJid, problemJid), writeObj(gradingConfig));

        updateGradingLastUpdateTime(userJid, problemJid);
    }

    public String getGradingEngine(String userJid, String problemJid) {
        return problemFs.readFromFile(getGradingEngineFilePath(userJid, problemJid));
    }

    public void updateGradingEngine(String userJid, String problemJid, String gradingEngine) {
        createUserCloneIfNotExists(userJid, problemJid);

        problemFs.writeToFile(getGradingEngineFilePath(userJid, problemJid), gradingEngine);

        updateGradingLastUpdateTime(userJid, problemJid);
    }

    public LanguageRestriction getLanguageRestriction(String userJid, String problemJid) {
        String languageRestriction = problemFs.readFromFile(getLanguageRestrictionFilePath(userJid, problemJid));
        try {
            return mapper.readValue(languageRestriction, LanguageRestriction.class);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public void updateLanguageRestriction(String userJid, String problemJid, LanguageRestriction languageRestriction) {
        createUserCloneIfNotExists(userJid, problemJid);

        problemFs.writeToFile(getLanguageRestrictionFilePath(userJid, problemJid), writeObj(languageRestriction));

        updateGradingLastUpdateTime(userJid, problemJid);
    }

    public void uploadGradingTestDataFile(String userJid, String problemJid, InputStream testDataFile, String filename) {
        createUserCloneIfNotExists(userJid, problemJid);

        problemFs.uploadPublicFile(getGradingTestDataDirPath(userJid, problemJid).resolve(filename), testDataFile);

        updateGradingLastUpdateTime(userJid, problemJid);
    }

    public void uploadGradingTestDataFileZipped(String userJid, String problemJid, InputStream testDataFileZipped) {
        createUserCloneIfNotExists(userJid, problemJid);

        problemFs.uploadZippedFiles(getGradingTestDataDirPath(userJid, problemJid), testDataFileZipped);

        updateGradingLastUpdateTime(userJid, problemJid);
    }

    public void deleteAllGradingTestDataFiles(String userJid, String problemJid) {
        createUserCloneIfNotExists(userJid, problemJid);

        Path testDataDirPath = getGradingTestDataDirPath(userJid, problemJid);
        problemFs.removeFile(testDataDirPath);
        problemFs.createDirectory(testDataDirPath);
        problemFs.createFile(testDataDirPath.resolve(".gitkeep"));

        updateGradingLastUpdateTime(userJid, problemJid);
    }

    public void uploadGradingHelperFile(String userJid, String problemJid, InputStream helperFile, String filename) {
        createUserCloneIfNotExists(userJid, problemJid);

        problemFs.uploadPublicFile(getGradingHelpersDirPath(userJid, problemJid).resolve(filename), helperFile);

        updateGradingLastUpdateTime(userJid, problemJid);
    }

    public void uploadGradingHelperFileZipped(String userJid, String problemJid, InputStream helperFileZipped) {
        createUserCloneIfNotExists(userJid, problemJid);

        problemFs.uploadZippedFiles(getGradingHelpersDirPath(userJid, problemJid), helperFileZipped);

        updateGradingLastUpdateTime(userJid, problemJid);
    }

    public void deleteAllGradingHelperFiles(String userJid, String problemJid) {
        createUserCloneIfNotExists(userJid, problemJid);

        Path helpersDirPath = getGradingHelpersDirPath(userJid, problemJid);
        problemFs.removeFile(helpersDirPath);
        problemFs.createDirectory(helpersDirPath);
        problemFs.createFile(helpersDirPath.resolve(".gitkeep"));

        updateGradingLastUpdateTime(userJid, problemJid);
    }

    public void deleteGradingTestDataFile(String userJid, String problemJid, String filename) {
        createUserCloneIfNotExists(userJid, problemJid);

        problemFs.removeFile(getGradingTestDataDirPath(userJid, problemJid).resolve(filename));

        updateGradingLastUpdateTime(userJid, problemJid);
    }

    public void deleteGradingHelperFile(String userJid, String problemJid, String filename) {
        createUserCloneIfNotExists(userJid, problemJid);

        problemFs.removeFile(getGradingHelpersDirPath(userJid, problemJid).resolve(filename));

        updateGradingLastUpdateTime(userJid, problemJid);
    }

    public List<FileInfo> getGradingTestDataFiles(String userJid, String problemJid) {
        return problemFs.listFilesInDirectory(getGradingTestDataDirPath(userJid, problemJid));
    }

    public List<FileInfo> getGradingHelperFiles(String userJid, String problemJid) {
        return problemFs.listFilesInDirectory(getGradingHelpersDirPath(userJid, problemJid));
    }

    public String getGradingTestDataFileURL(String userJid, String problemJid, String filename) {
        return problemFs.getPublicFileUrl(getGradingTestDataDirPath(userJid, problemJid).resolve(filename));
    }


    public String getGradingHelperFileURL(String userJid, String problemJid, String filename) {
        return problemFs.getPublicFileUrl(getGradingHelpersDirPath(userJid, problemJid).resolve(filename));
    }

    public ProblemSubmissionConfig getProgrammingProblemSubmissionConfig(String problemJid) {
        return new ProblemSubmissionConfig.Builder()
                .sourceKeys(getGradingConfig(null, problemJid).getSourceFileFields())
                .gradingEngine(getGradingEngine(null, problemJid))
                .gradingLanguageRestriction(getLanguageRestriction(null, problemJid))
                .gradingLastUpdateTime(getGradingLastUpdateTime(null, problemJid))
                .build();
    }

    public ScoringConfig getProgrammingProblemScoringConfig(String problemJid) {
        return getGradingConfig(null, problemJid).getScoringConfig().orElse(ScoringConfig.DEFAULT);
    }

    private void updateGradingLastUpdateTime(String userJid, String problemJid) {
        problemFs.writeToFile(getGradingLastUpdateTimeFilePath(userJid, problemJid), "" + System.currentTimeMillis());
    }

    private Path getGradingDirPath(String userJid, String problemJid) {
        return getRootDirPath(userJid, problemJid).resolve("grading");
    }

    private Path getGradingTestDataDirPath(String userJid, String problemJid) {
        return getGradingDirPath(userJid, problemJid).resolve("testdata");
    }

    private Path getGradingHelpersDirPath(String userJid, String problemJid) {
        return getGradingDirPath(userJid, problemJid).resolve("helpers");
    }

    private Path getGradingConfigFilePath(String userJid, String problemJid) {
        return getGradingDirPath(userJid, problemJid).resolve("config.json");
    }

    private Path getGradingEngineFilePath(String userJid, String problemJid) {
        return getGradingDirPath(userJid, problemJid).resolve("engine.txt");
    }

    private Path getLanguageRestrictionFilePath(String userJid, String problemJid) {
        return getGradingDirPath(userJid, problemJid).resolve("languageRestriction.txt");
    }

    private Path getGradingLastUpdateTimeFilePath(String userJid, String problemJid) {
        return getGradingDirPath(userJid, problemJid).resolve("lastUpdateTime.txt");
    }
}

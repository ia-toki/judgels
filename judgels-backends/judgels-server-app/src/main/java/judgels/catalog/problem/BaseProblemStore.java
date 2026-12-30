package judgels.catalog.problem;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import judgels.core.fs.FileSystem;
import judgels.core.git.Git;

public abstract class BaseProblemStore {
    protected final ObjectMapper mapper;
    protected final FileSystem problemFs;
    protected final Git problemGit;

    protected BaseProblemStore(ObjectMapper mapper, FileSystem problemFs, Git problemGit) {
        this.mapper = mapper;
        this.problemFs = problemFs;
        this.problemGit = problemGit;
    }

    protected Path getOriginDirPath(String problemJid) {
        return Paths.get("problems", problemJid);
    }

    protected Path getClonesDirPath(String problemJid) {
        return Paths.get("problem-clones", problemJid);
    }

    protected Path getCloneDirPath(String userJid, String problemJid) {
        return getClonesDirPath(problemJid).resolve(userJid);
    }

    protected Path getRootDirPath(String userJid, String problemJid) {
        Path origin = getOriginDirPath(problemJid);
        if (userJid == null) {
            return origin;
        }

        Path root = getCloneDirPath(userJid, problemJid);
        if (!problemFs.directoryExists(root)) {
            return origin;
        } else {
            return root;
        }
    }

    /**
     * Creates the clone that holds the user's local changes, unless it is already there.
     *
     * Every method that writes the files of a user must call this first, because without a clone,
     * {@link #getRootDirPath} returns the origin. A null user writes to the origin, e.g. to create a problem.
     */
    protected void createUserCloneIfNotExists(String userJid, String problemJid) {
        if (userJid == null) {
            return;
        }

        Path root = getCloneDirPath(userJid, problemJid);
        if (!problemFs.directoryExists(root)) {
            problemGit.clone(getOriginDirPath(problemJid), root);
        }
    }

    protected String writeObj(Object obj) {
        try {
            return mapper.writeValueAsString(obj);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}

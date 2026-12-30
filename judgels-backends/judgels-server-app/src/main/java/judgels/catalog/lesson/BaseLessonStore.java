package judgels.catalog.lesson;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import judgels.core.fs.FileSystem;
import judgels.core.git.Git;

public abstract class BaseLessonStore {
    protected final ObjectMapper mapper;
    protected final FileSystem lessonFs;
    protected final Git lessonGit;

    public BaseLessonStore(ObjectMapper mapper, FileSystem lessonFs, Git lessonGit) {
        this.mapper = mapper;
        this.lessonFs = lessonFs;
        this.lessonGit = lessonGit;
    }

    protected Path getOriginDirPath(String lessonJid) {
        return Paths.get("lessons", lessonJid);
    }

    protected Path getClonesDirPath(String lessonJid) {
        return Paths.get("lesson-clones", lessonJid);
    }

    protected Path getCloneDirPath(String userJid, String lessonJid) {
        return getClonesDirPath(lessonJid).resolve(userJid);
    }

    protected Path getRootDirPath(FileSystem fs, String userJid, String lessonJid) {
        Path origin = getOriginDirPath(lessonJid);
        if (userJid == null) {
            return origin;
        }

        Path root = getCloneDirPath(userJid, lessonJid);
        if (!lessonFs.directoryExists(root)) {
            return origin;
        } else {
            return root;
        }
    }

    /**
     * Creates the clone that holds the user's local changes, unless it is already there.
     *
     * Every method that writes the files of a user must call this first, because without a clone,
     * {@link #getRootDirPath} returns the origin. A null user writes to the origin, e.g. to create a lesson.
     */
    protected void createUserCloneIfNotExists(String userJid, String lessonJid) {
        if (userJid == null) {
            return;
        }

        Path root = getCloneDirPath(userJid, lessonJid);
        if (!lessonFs.directoryExists(root)) {
            lessonGit.clone(getOriginDirPath(lessonJid), root);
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

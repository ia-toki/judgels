package judgels.catalog.lesson.version;

import static com.google.common.base.Preconditions.checkArgument;

import com.google.common.collect.Lists;
import jakarta.inject.Inject;
import jakarta.ws.rs.NotFoundException;
import java.util.List;
import judgels.api.catalog.lesson.LessonErrors;
import judgels.catalog.lesson.LessonStore;
import judgels.core.git.GitCommit;

/**
 * Moves a lesson's files between the actor's clone, which holds their local changes, and the origin,
 * which holds the committed versions that training uses.
 */
public class LessonVersionService {
    private final LessonStore lessonStore;
    private final LessonVersionStore versionStore;

    @Inject
    public LessonVersionService(LessonStore lessonStore, LessonVersionStore versionStore) {
        this.lessonStore = lessonStore;
        this.versionStore = versionStore;
    }

    public void commitLocalChanges(String actorJid, String lessonJid, String title, String description) {
        checkHasLocalChanges(actorJid, lessonJid);

        if (versionStore.fetchUserClone(actorJid, lessonJid)) {
            throw LessonErrors.versionLocalChangesOutdated();
        }
        if (!versionStore.commitThenMergeUserClone(actorJid, lessonJid, title, description)
                || !versionStore.pushUserClone(actorJid, lessonJid)) {
            throw LessonErrors.versionLocalChangesConflict();
        }

        versionStore.discardUserClone(actorJid, lessonJid);
    }

    public void rebaseLocalChanges(String actorJid, String lessonJid) {
        checkHasLocalChanges(actorJid, lessonJid);

        versionStore.fetchUserClone(actorJid, lessonJid);
        if (!versionStore.updateUserClone(actorJid, lessonJid)) {
            throw LessonErrors.versionLocalChangesConflict();
        }
    }

    public void discardLocalChanges(String actorJid, String lessonJid) {
        if (lessonStore.userCloneExists(actorJid, lessonJid)) {
            versionStore.discardUserClone(actorJid, lessonJid);
        }
    }

    public void restoreVersion(String actorJid, String lessonJid, String versionHash) {
        // Local changes were made on top of the latest version, which a restore replaces.
        checkArgument(!lessonStore.userCloneExists(actorJid, lessonJid),
                "Restoring a version is not allowed if there are local changes.");

        List<String> hashes = Lists.transform(versionStore.getVersions(null, lessonJid), GitCommit::getHash);
        if (!hashes.contains(versionHash)) {
            throw new NotFoundException("Version '" + versionHash + "' not found.");
        }
        // The latest version is already the current one.
        checkArgument(hashes.indexOf(versionHash) != 0, "Version '%s' is already the latest one.", versionHash);

        versionStore.restore(lessonJid, versionHash);
    }

    private void checkHasLocalChanges(String actorJid, String lessonJid) {
        checkArgument(lessonStore.userCloneExists(actorJid, lessonJid), "There are no local changes.");
    }
}

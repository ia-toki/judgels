package judgels.catalog.lesson;

import jakarta.inject.Inject;
import judgels.api.catalog.lesson.Lesson;
import judgels.user.role.TrainingAdminRoleChecker;

public class LessonRoleChecker {
    private final TrainingAdminRoleChecker roleChecker;

    @Inject
    public LessonRoleChecker(TrainingAdminRoleChecker roleChecker) {
        this.roleChecker = roleChecker;
    }

    public boolean isAdmin(String actorJid) {
        return roleChecker.isAdmin(actorJid);
    }

    public boolean canView(String actorJid, Lesson lesson) {
        return isAdmin(actorJid) || isAuthor(actorJid, lesson);
    }

    public boolean canEdit(String actorJid, Lesson lesson) {
        return canView(actorJid, lesson);
    }

    private boolean isAuthor(String actorJid, Lesson lesson) {
        return lesson.getAuthorJid().equals(actorJid);
    }
}

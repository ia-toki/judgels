package judgels.catalog.lesson;

import jakarta.inject.Inject;
import judgels.api.catalog.lesson.Lesson;
import judgels.catalog.lesson.partner.LessonPartnerStore;
import judgels.user.role.TrainingAdminRoleChecker;

public class LessonRoleChecker {
    private final TrainingAdminRoleChecker roleChecker;
    private final LessonPartnerStore partnerStore;

    @Inject
    public LessonRoleChecker(TrainingAdminRoleChecker roleChecker, LessonPartnerStore partnerStore) {
        this.roleChecker = roleChecker;
        this.partnerStore = partnerStore;
    }

    public boolean isAdmin(String actorJid) {
        return roleChecker.isAdmin(actorJid);
    }

    public boolean canView(String actorJid, Lesson lesson) {
        return isAuthorOrAbove(actorJid, lesson)
                || isPartner(actorJid, lesson);
    }

    // Every partner can edit the lesson, so whoever can view it can edit it too.
    public boolean canEdit(String actorJid, Lesson lesson) {
        return canView(actorJid, lesson);
    }

    public boolean isAuthor(String actorJid, Lesson lesson) {
        return lesson.getAuthorJid().equals(actorJid);
    }

    public boolean isAuthorOrAbove(String actorJid, Lesson lesson) {
        return isAdmin(actorJid) || isAuthor(actorJid, lesson);
    }

    private boolean isPartner(String actorJid, Lesson lesson) {
        return partnerStore.isPartner(lesson.getJid(), actorJid);
    }
}

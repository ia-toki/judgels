package judgels.user.role;

import jakarta.inject.Inject;
import judgels.api.user.role.UserRole;

public class TrainingAdminRoleChecker {
    private final UserRoleStore userRoleStore;

    @Inject
    public TrainingAdminRoleChecker(UserRoleStore userRoleStore) {
        this.userRoleStore = userRoleStore;
    }

    public boolean isAdmin(String userJid) {
        return userRoleStore.getRoles(userJid).contains(UserRole.TRAINING_ADMIN);
    }
}

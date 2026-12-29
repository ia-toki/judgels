package judgels.user.role;

import com.google.common.collect.Sets;
import jakarta.inject.Inject;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import judgels.api.user.role.UserRole;
import judgels.api.user.role.UserWithRoles;
import judgels.persistence.api.Page;
import judgels.persistence.dao.UserRoleDao;
import judgels.persistence.model.UserRoleModel;

public class UserRoleStore {
    private final UserRoleDao userRoleDao;

    @Inject
    public UserRoleStore(UserRoleDao userRoleDao) {
        this.userRoleDao = userRoleDao;
    }

    public Set<UserRole> getRoles(String userJid) {
        return expand(fromModels(userRoleDao.selectAllByUserJid(userJid)));
    }

    public List<String> getUserJidsByRole(UserRole role) {
        return userRoleDao.selectAllByRole(role).stream()
                .map(m -> m.userJid)
                .collect(Collectors.toList());
    }

    public Page<UserWithRoles> getUsersWithRoles(Set<UserRole> roles, String term, int pageNumber, int pageSize) {
        Page<String> userJids = userRoleDao.selectPagedUserJidsByRoles(roles, term, pageNumber, pageSize);

        Map<String, Set<UserRole>> rolesByUserJid = new HashMap<>();
        for (UserRoleModel m : userRoleDao.selectAllByUserJids(userJids.getPage())) {
            rolesByUserJid.computeIfAbsent(m.userJid, k -> EnumSet.noneOf(UserRole.class)).add(UserRole.valueOf(m.role));
        }

        return userJids.mapPage(page -> page.stream()
                .<UserWithRoles>map(userJid -> new UserWithRoles.Builder()
                        .userJid(userJid)
                        .roles(expand(rolesByUserJid.getOrDefault(userJid, EnumSet.noneOf(UserRole.class))))
                        .build())
                .toList());
    }

    public void setRoles(String userJid, Set<UserRole> roles, Set<UserRole> scope) {
        Set<UserRole> held = EnumSet.noneOf(UserRole.class);
        for (UserRoleModel m : userRoleDao.selectAllByUserJid(userJid)) {
            UserRole role = UserRole.valueOf(m.role);
            if (roles.contains(role) || !scope.contains(role)) {
                held.add(role);
            } else {
                userRoleDao.delete(m);
            }
        }
        userRoleDao.flush();

        for (UserRole role : roles) {
            if (scope.contains(role) && !held.contains(role)) {
                insert(userJid, role);
            }
        }
    }

    public boolean addRoles(String userJid, Set<UserRole> roles) {
        Set<UserRole> newRoles = Sets.difference(roles, getRoles(userJid));
        for (UserRole role : newRoles) {
            insert(userJid, role);
        }
        return !newRoles.isEmpty();
    }

    private void insert(String userJid, UserRole role) {
        UserRoleModel m = new UserRoleModel();
        m.userJid = userJid;
        m.role = role.name();
        userRoleDao.insert(m);
    }

    private static Set<UserRole> fromModels(Collection<UserRoleModel> models) {
        Set<UserRole> roles = EnumSet.noneOf(UserRole.class);
        for (UserRoleModel m : models) {
            roles.add(UserRole.valueOf(m.role));
        }
        return roles;
    }

    private static Set<UserRole> expand(Set<UserRole> roles) {
        if (roles.contains(UserRole.SUPERADMIN)) {
            return EnumSet.allOf(UserRole.class);
        }
        return roles;
    }
}

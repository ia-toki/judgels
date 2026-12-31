package judgels.user.role;

import static com.google.common.base.Preconditions.checkArgument;
import static jakarta.ws.rs.core.HttpHeaders.AUTHORIZATION;
import static jakarta.ws.rs.core.MediaType.APPLICATION_JSON;
import static judgels.core.JudgelsRequestChecks.checkAllowed;

import com.google.common.collect.Lists;
import com.google.common.collect.Sets;
import io.dropwizard.hibernate.UnitOfWork;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import java.util.Map;
import java.util.Set;
import judgels.api.profile.Profile;
import judgels.api.user.UsersAddResponse;
import judgels.api.user.UsersRemoveResponse;
import judgels.api.user.role.UserRole;
import judgels.api.user.role.UserRolesAddData;
import judgels.api.user.role.UserRolesRemoveData;
import judgels.api.user.role.UserRolesResponse;
import judgels.api.user.role.UserWithRoles;
import judgels.core.api.AuthHeader;
import judgels.persistence.api.Page;
import judgels.profile.ProfileStore;
import judgels.session.ActorChecker;
import judgels.user.UserBatchEditor;
import judgels.user.UserRoleChecker;

@Path("/api/v2/user-roles")
public class UserRoleResource {
    private static final int PAGE_SIZE = 20;

    @Inject protected ActorChecker actorChecker;
    @Inject protected UserRoleChecker roleChecker;
    @Inject protected UserBatchEditor userBatchEditor;
    @Inject protected UserRoleStore userRoleStore;
    @Inject protected ProfileStore profileStore;

    @Inject public UserRoleResource() {}

    @GET
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public UserRolesResponse getRoles(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @QueryParam("role") Set<UserRole> rolesFilter,
            @QueryParam("term") @DefaultValue("") String termFilter,
            @QueryParam("page") @DefaultValue("1") int pageNumber) {

        String actorJid = actorChecker.check(authHeader);
        Set<UserRole> manageableRoles = roleChecker.getManageableRoles(actorJid);
        checkAllowed(!manageableRoles.isEmpty());

        Set<UserRole> roles = rolesFilter.isEmpty() ? manageableRoles : rolesFilter;
        checkAllowed(manageableRoles.containsAll(roles));

        Page<UserWithRoles> users = userRoleStore.getUsersWithRoles(roles, termFilter, pageNumber, PAGE_SIZE)
                .mapPage(page -> Lists.transform(page, u -> withOnlyRoles(u, manageableRoles)));

        var userJids = Lists.transform(users.getPage(), UserWithRoles::getUserJid);
        Map<String, Profile> profilesMap = profileStore.getProfiles(userJids);

        return new UserRolesResponse.Builder()
                .data(users)
                .profilesMap(profilesMap)
                .build();
    }

    @POST
    @Path("/add")
    @Consumes(APPLICATION_JSON)
    @Produces(APPLICATION_JSON)
    @UnitOfWork
    public UsersAddResponse addRoles(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            UserRolesAddData data) {

        String actorJid = actorChecker.check(authHeader);
        Set<UserRole> manageableRoles = roleChecker.getManageableRoles(actorJid);
        checkAllowed(!manageableRoles.isEmpty());

        checkArgument(data.getUsernames().size() <= 100, "Cannot add more than 100 users.");
        checkRoles(data.getRoles(), manageableRoles);
        checkArgument(!data.getRoles().isEmpty(), "No role given.");

        return userBatchEditor.addUsers(
                data.getUsernames(),
                userJid -> userRoleStore.addRoles(userJid, data.getRoles()));
    }

    @POST
    @Path("/remove")
    @Consumes(APPLICATION_JSON)
    @Produces(APPLICATION_JSON)
    @UnitOfWork
    public UsersRemoveResponse removeRoles(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            UserRolesRemoveData data) {

        String actorJid = actorChecker.check(authHeader);
        Set<UserRole> manageableRoles = roleChecker.getManageableRoles(actorJid);
        checkAllowed(!manageableRoles.isEmpty());

        checkArgument(data.getUsernames().size() <= 100, "Cannot remove more than 100 users.");
        checkArgument(!data.getRoles().contains(UserRole.SUPERADMIN), "Cannot remove %s.", UserRole.SUPERADMIN);
        checkRoles(data.getRoles(), manageableRoles);
        checkArgument(!data.getRoles().isEmpty(), "No role given.");

        return userBatchEditor.removeUsers(
                data.getUsernames(),
                userJid -> {
                    checkAllowed(!userJid.equals(actorJid) || !data.getRoles().contains(UserRole.SYSTEM_ADMIN));
                    return userRoleStore.removeRoles(userJid, data.getRoles());
                });
    }

    private static void checkRoles(Set<UserRole> roles, Set<UserRole> manageableRoles) {
        for (UserRole role : roles) {
            checkArgument(role != UserRole.SUPERADMIN, "Cannot grant %s.", role);
            checkAllowed(manageableRoles.contains(role));
        }
    }

    private static UserWithRoles withOnlyRoles(UserWithRoles user, Set<UserRole> roles) {
        return new UserWithRoles.Builder()
                .userJid(user.getUserJid())
                .roles(Sets.filter(user.getRoles(), r -> r == UserRole.SUPERADMIN || roles.contains(r)))
                .build();
    }
}

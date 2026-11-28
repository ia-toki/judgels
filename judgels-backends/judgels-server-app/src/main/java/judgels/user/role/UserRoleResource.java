package judgels.user.role;

import static com.google.common.base.Preconditions.checkArgument;
import static jakarta.ws.rs.core.HttpHeaders.AUTHORIZATION;
import static jakarta.ws.rs.core.MediaType.APPLICATION_JSON;
import static judgels.core.JudgelsRequestChecks.checkAllowed;
import static judgels.core.JudgelsRequestChecks.checkFound;

import com.google.common.collect.Lists;
import com.google.common.collect.Sets;
import io.dropwizard.hibernate.UnitOfWork;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import judgels.api.profile.Profile;
import judgels.api.user.role.UserRole;
import judgels.api.user.role.UserRolesAddData;
import judgels.api.user.role.UserRolesAddResponse;
import judgels.api.user.role.UserRolesResponse;
import judgels.api.user.role.UserWithRoles;
import judgels.core.api.AuthHeader;
import judgels.persistence.api.Page;
import judgels.profile.ProfileStore;
import judgels.session.ActorChecker;
import judgels.user.UserRoleChecker;
import judgels.user.UserStore;

@Path("/api/v2/user-roles")
public class UserRoleResource {
    private static final int PAGE_SIZE = 20;

    @Inject protected ActorChecker actorChecker;
    @Inject protected UserRoleChecker roleChecker;
    @Inject protected UserStore userStore;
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
    public UserRolesAddResponse addRoles(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            UserRolesAddData data) {

        String actorJid = actorChecker.check(authHeader);
        Set<UserRole> manageableRoles = roleChecker.getManageableRoles(actorJid);
        checkAllowed(!manageableRoles.isEmpty());

        checkArgument(data.getUsernames().size() <= 100, "Cannot add more than 100 users.");
        checkRoles(data.getRoles(), manageableRoles);
        checkArgument(!data.getRoles().isEmpty(), "No role given.");

        Map<String, String> usernameToJidMap = userStore.translateUsernamesToJids(data.getUsernames());
        for (String userJid : usernameToJidMap.values()) {
            if (!isSuperadmin(userJid)) {
                userRoleStore.addRoles(userJid, data.getRoles());
            }
        }

        Map<String, Profile> userJidToProfileMap = profileStore.getProfiles(usernameToJidMap.values());
        Map<String, Profile> addedUserProfilesMap = usernameToJidMap.keySet()
                .stream()
                .collect(Collectors.toMap(u -> u, u -> userJidToProfileMap.get(usernameToJidMap.get(u))));

        return new UserRolesAddResponse.Builder()
                .addedUserProfilesMap(addedUserProfilesMap)
                .build();
    }

    @PUT
    @Path("/{userJid}")
    @Consumes(APPLICATION_JSON)
    @UnitOfWork
    public void setRoles(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("userJid") String userJid,
            Set<UserRole> roles) {

        String actorJid = actorChecker.check(authHeader);
        Set<UserRole> manageableRoles = roleChecker.getManageableRoles(actorJid);
        checkAllowed(!manageableRoles.isEmpty());
        checkFound(userStore.getUserByJid(userJid));

        checkRoles(roles, manageableRoles);
        checkAllowed(!isSuperadmin(userJid));
        checkAllowed(!userJid.equals(actorJid)
                || !manageableRoles.contains(UserRole.SYSTEM_ADMIN)
                || roles.contains(UserRole.SYSTEM_ADMIN));

        userRoleStore.setRoles(userJid, roles, manageableRoles);
    }

    private boolean isSuperadmin(String userJid) {
        return userRoleStore.getRoles(userJid).contains(UserRole.SUPERADMIN);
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

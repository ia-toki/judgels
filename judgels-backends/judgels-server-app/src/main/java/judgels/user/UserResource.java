package judgels.user;

import static com.google.common.base.Preconditions.checkArgument;
import static jakarta.ws.rs.core.HttpHeaders.AUTHORIZATION;
import static jakarta.ws.rs.core.MediaType.APPLICATION_JSON;
import static jakarta.ws.rs.core.MediaType.TEXT_PLAIN;
import static judgels.core.JudgelsRequestChecks.checkAllowed;
import static judgels.core.JudgelsRequestChecks.checkFound;

import com.google.common.collect.Lists;
import com.opencsv.CSVWriterBuilder;
import com.opencsv.ICSVWriter;
import io.dropwizard.hibernate.UnitOfWork;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import java.io.IOException;
import java.io.StringWriter;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import judgels.api.user.User;
import judgels.api.user.UserData;
import judgels.api.user.UserUpdateData;
import judgels.api.user.UsersImportResponse;
import judgels.api.user.UsersResponse;
import judgels.core.api.AuthHeader;
import judgels.persistence.Model_;
import judgels.persistence.api.OrderDir;
import judgels.persistence.api.Page;
import judgels.persistence.model.UserModel_;
import judgels.session.ActorChecker;
import judgels.session.SessionStore;

@Path("/api/v2/users")
public class UserResource {
    private static final int PAGE_SIZE = 250;
    private static final List<String> ORDER_BY_COLUMNS =
            List.of(Model_.ID, UserModel_.USERNAME, UserModel_.EMAIL, Model_.CREATED_AT);

    @Inject protected ActorChecker actorChecker;
    @Inject protected UserRoleChecker roleChecker;
    @Inject protected UserStore userStore;
    @Inject protected SessionStore sessionStore;
    @Inject protected UserCreator userCreator;

    @Inject public UserResource() {}

    @POST
    @Path("/export")
    @Consumes(APPLICATION_JSON)
    @Produces(TEXT_PLAIN)
    @UnitOfWork(readOnly = true)
    public String exportUsers(
            @HeaderParam(AUTHORIZATION) Optional<AuthHeader> authHeader,
            List<String> usernames) {

        String actorJid = actorChecker.check(authHeader);
        boolean canAdminister = roleChecker.canAdminister(actorJid);

        checkArgument(usernames.size() <= 100, "Cannot get more than 100 users.");

        Map<String, User> usersMap = userStore.getUsersByUsername(Set.copyOf(usernames));
        List<User> users = usernames.stream()
                .map(username -> checkFound("User", username, Optional.ofNullable(usersMap.get(username))))
                .collect(Collectors.toList());

        StringWriter csv = new StringWriter();
        ICSVWriter writer = (new CSVWriterBuilder(csv)).build();

        List<String> header = new ArrayList<>();
        header.add("username");
        header.add("jid");
        if (canAdminister) {
            header.add("email");
        }

        writer.writeNext(header.toArray(new String[0]), false);
        for (User user : users) {
            List<String> row = new ArrayList<>();
            row.add(user.getUsername());
            row.add(user.getJid());
            if (canAdminister) {
                row.add(user.getEmail());
            }
            writer.writeNext(row.toArray(new String[0]), false);
        }
        return csv.toString();
    }

    @GET
    @Path("/{userJid}")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public User getUser(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("userJid") String userJid) {

        String actorJid = actorChecker.check(authHeader);
        checkAllowed(roleChecker.canManage(actorJid, userJid));

        return checkFound("User", userJid, userStore.getUserByJid(userJid));
    }

    @GET
    @Path("/me")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public User getMyself(@HeaderParam(AUTHORIZATION) AuthHeader authHeader) {
        String actorJid = actorChecker.check(authHeader);
        return checkFound("User", actorJid, userStore.getUserByJid(actorJid));
    }

    @GET
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public UsersResponse getUsers(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @QueryParam("term") Optional<String> term,
            @QueryParam("orderBy") Optional<String> orderBy,
            @QueryParam("orderDir") Optional<OrderDir> orderDir,
            @QueryParam("page") @DefaultValue("1") int pageNumber) {

        String actorJid = actorChecker.check(authHeader);
        checkAllowed(roleChecker.canAdminister(actorJid));

        orderBy.ifPresent(column -> checkArgument(
                ORDER_BY_COLUMNS.contains(column),
                "Unknown orderBy: '%s'. Allowed: %s.", column, String.join(", ", ORDER_BY_COLUMNS)));

        Page<User> users = userStore.getUsers(term, pageNumber, PAGE_SIZE, orderBy, orderDir);

        var userJids = Lists.transform(users.getPage(), User::getJid);
        Map<String, Instant> lastSessionTimesMap = sessionStore.getLatestSessionTimeByUserJids(userJids);
        return new UsersResponse.Builder()
                .data(users)
                .lastSessionTimesMap(lastSessionTimesMap)
                .build();
    }

    @POST
    @Consumes(APPLICATION_JSON)
    @Produces(APPLICATION_JSON)
    @UnitOfWork
    public User createUser(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            UserData data) {

        String actorJid = actorChecker.check(authHeader);
        checkAllowed(roleChecker.canAdminister(actorJid));

        return userStore.createUser(data);
    }

    @POST
    @Path("/{userJid}")
    @Consumes(APPLICATION_JSON)
    @Produces(APPLICATION_JSON)
    @UnitOfWork
    public User updateUser(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("userJid") String userJid,
            UserUpdateData data) {

        String actorJid = actorChecker.check(authHeader);
        checkAllowed(roleChecker.canAdminister(actorJid));
        checkFound("User", userJid, userStore.getUserByJid(userJid));

        User user = userStore.updateUser(userJid, data);
        if (data.getPassword().isPresent()) {
            sessionStore.deleteSessionsByUserJid(userJid);
        }
        return user;
    }

    @POST
    @Path("/import")
    @Consumes(TEXT_PLAIN)
    @Produces(APPLICATION_JSON)
    @UnitOfWork
    public UsersImportResponse importUsers(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            String csv) throws IOException {

        String actorJid = actorChecker.check(authHeader);
        checkAllowed(roleChecker.canAdminister(actorJid));

        UserCreator.ImportUsersResult result = userCreator.importUsers(csv);
        if (result.errorMessage.isPresent()) {
            throw new IllegalArgumentException(result.errorMessage.get());
        }

        return new UsersImportResponse.Builder()
                .createdUsernames(result.createdUsernames)
                .updatedUsernames(result.updatedUsernames)
                .build();
    }

    @GET
    @Path("/username/{username}")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public User getUserByUsername(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("username") String username) {

        String actorJid = actorChecker.check(authHeader);
        checkAllowed(roleChecker.canAdminister(actorJid));

        return checkFound("User", username, userStore.getUserByUsername(username));
    }
}

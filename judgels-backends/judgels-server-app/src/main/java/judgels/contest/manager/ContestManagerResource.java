package judgels.contest.manager;

import static com.google.common.base.Preconditions.checkArgument;
import static jakarta.ws.rs.core.HttpHeaders.AUTHORIZATION;
import static jakarta.ws.rs.core.MediaType.APPLICATION_JSON;
import static judgels.core.JudgelsRequestChecks.checkAllowed;
import static judgels.core.JudgelsRequestChecks.checkFound;

import com.google.common.collect.Lists;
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
import java.util.Map;
import judgels.api.contest.Contest;
import judgels.api.contest.manager.ContestManager;
import judgels.api.contest.manager.ContestManagerConfig;
import judgels.api.contest.manager.ContestManagersResponse;
import judgels.api.profile.Profile;
import judgels.api.user.UsersAddData;
import judgels.api.user.UsersAddResponse;
import judgels.api.user.UsersRemoveData;
import judgels.api.user.UsersRemoveResponse;
import judgels.contest.ContestStore;
import judgels.contest.log.ContestLogger;
import judgels.core.api.AuthHeader;
import judgels.persistence.api.Page;
import judgels.profile.ProfileStore;
import judgels.session.ActorChecker;
import judgels.user.UserBatchEditor;

@Path("/api/v2/contests/{contestJid}/managers")
public class ContestManagerResource {
    private static final int PAGE_SIZE = 250;

    @Inject protected ActorChecker actorChecker;
    @Inject protected ContestStore contestStore;
    @Inject protected ContestLogger contestLogger;
    @Inject protected ContestManagerRoleChecker managerRoleChecker;
    @Inject protected ContestManagerStore managerStore;
    @Inject protected ProfileStore profileStore;
    @Inject protected UserBatchEditor userBatchEditor;

    @Inject public ContestManagerResource() {}

    @GET
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ContestManagersResponse getManagers(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("contestJid") String contestJid,
            @QueryParam("page") @DefaultValue("1") int pageNumber) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(managerRoleChecker.canView(actorJid, contest));

        Page<ContestManager> managers = managerStore.getManagers(contestJid, pageNumber, PAGE_SIZE);

        var userJids = Lists.transform(managers.getPage(), ContestManager::getUserJid);
        Map<String, Profile> profilesMap = profileStore.getProfiles(userJids, contest.getBeginTime());

        boolean canManage = managerRoleChecker.canManage(actorJid);
        ContestManagerConfig config = new ContestManagerConfig.Builder()
                .canManage(canManage)
                .build();

        contestLogger.log(contestJid, "OPEN_MANAGERS");

        return new ContestManagersResponse.Builder()
                .data(managers)
                .profilesMap(profilesMap)
                .config(config)
                .build();
    }

    @POST
    @Path("/add")
    @Consumes(APPLICATION_JSON)
    @Produces(APPLICATION_JSON)
    @UnitOfWork
    public UsersAddResponse addManagers(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("contestJid") String contestJid,
            UsersAddData data) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(managerRoleChecker.canManage(actorJid));

        checkArgument(data.getUsernames().size() <= 100, "Cannot add more than 100 users.");

        UsersAddResponse response = userBatchEditor.addUsers(
                data.getUsernames(),
                userJid -> managerStore.upsertManager(contestJid, userJid));

        contestLogger.log(contestJid, "ADD_MANAGERS");

        return response;
    }

    @POST
    @Path("/remove")
    @Consumes(APPLICATION_JSON)
    @Produces(APPLICATION_JSON)
    @UnitOfWork
    public UsersRemoveResponse removeManagers(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("contestJid") String contestJid,
            UsersRemoveData data) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(managerRoleChecker.canManage(actorJid));

        checkArgument(data.getUsernames().size() <= 100, "Cannot remove more than 100 users.");

        UsersRemoveResponse response = userBatchEditor.removeUsers(
                data.getUsernames(),
                userJid -> managerStore.deleteManager(contestJid, userJid));

        contestLogger.log(contestJid, "REMOVE_MANAGERS");

        return response;
    }
}

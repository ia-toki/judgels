package judgels.contest.supervisor;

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
import judgels.api.contest.supervisor.ContestSupervisor;
import judgels.api.contest.supervisor.ContestSupervisorsAddData;
import judgels.api.contest.supervisor.ContestSupervisorsResponse;
import judgels.api.profile.Profile;
import judgels.api.user.UsersAddResponse;
import judgels.api.user.UsersRemoveData;
import judgels.api.user.UsersRemoveResponse;
import judgels.contest.ContestRoleChecker;
import judgels.contest.ContestStore;
import judgels.contest.log.ContestLogger;
import judgels.core.api.AuthHeader;
import judgels.persistence.api.Page;
import judgels.profile.ProfileStore;
import judgels.session.ActorChecker;
import judgels.user.UserBatchEditor;

@Path("/api/v2/contests/{contestJid}/supervisors")
public class ContestSupervisorResource {
    private static final int PAGE_SIZE = 250;

    @Inject protected ActorChecker actorChecker;
    @Inject protected ContestStore contestStore;
    @Inject protected ContestLogger contestLogger;
    @Inject protected ContestRoleChecker roleChecker;
    @Inject protected ContestSupervisorStore supervisorStore;
    @Inject protected ProfileStore profileStore;
    @Inject protected UserBatchEditor userBatchEditor;

    @Inject public ContestSupervisorResource() {}

    @GET
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ContestSupervisorsResponse getSupervisors(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("contestJid") String contestJid,
            @QueryParam("page") @DefaultValue("1") int pageNumber) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(roleChecker.canSupervise(actorJid, contest));

        Page<ContestSupervisor> supervisors = supervisorStore.getSupervisors(contestJid, pageNumber, PAGE_SIZE);

        var userJids = Lists.transform(supervisors.getPage(), ContestSupervisor::getUserJid);
        Map<String, Profile> profilesMap = profileStore.getProfiles(userJids, contest.getBeginTime());

        contestLogger.log(contestJid, "OPEN_SUPERVISORS");

        return new ContestSupervisorsResponse.Builder()
                .data(supervisors)
                .profilesMap(profilesMap)
                .build();
    }

    @POST
    @Path("/add")
    @Consumes(APPLICATION_JSON)
    @Produces(APPLICATION_JSON)
    @UnitOfWork
    public UsersAddResponse addSupervisors(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("contestJid") String contestJid,
            ContestSupervisorsAddData data) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(roleChecker.canManage(actorJid, contest));

        checkArgument(data.getUsernames().size() <= 100, "Cannot add more than 100 users.");

        UsersAddResponse response = userBatchEditor.addUsers(
                data.getUsernames(),
                userJid -> supervisorStore.upsertSupervisor(contestJid, userJid, data.getManagementPermissions()));

        contestLogger.log(contestJid, "ADD_SUPERVISORS");

        return response;
    }

    @POST
    @Path("/remove")
    @Consumes(APPLICATION_JSON)
    @Produces(APPLICATION_JSON)
    @UnitOfWork
    public UsersRemoveResponse removeSupervisors(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("contestJid") String contestJid,
            UsersRemoveData data) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(roleChecker.canManage(actorJid, contest));

        checkArgument(data.getUsernames().size() <= 100, "Cannot remove more than 100 users.");

        UsersRemoveResponse response = userBatchEditor.removeUsers(
                data.getUsernames(),
                userJid -> supervisorStore.deleteSupervisor(contestJid, userJid));

        contestLogger.log(contestJid, "REMOVE_SUPERVISORS");

        return response;
    }
}

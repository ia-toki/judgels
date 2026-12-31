package judgels.contest.contestant;

import static com.google.common.base.Preconditions.checkArgument;
import static jakarta.ws.rs.core.HttpHeaders.AUTHORIZATION;
import static jakarta.ws.rs.core.MediaType.APPLICATION_JSON;
import static judgels.core.JudgelsRequestChecks.checkAllowed;
import static judgels.core.JudgelsRequestChecks.checkFound;

import com.google.common.collect.Lists;
import io.dropwizard.hibernate.UnitOfWork;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import java.util.Map;
import java.util.Optional;
import judgels.api.contest.Contest;
import judgels.api.contest.contestant.ApprovedContestContestantsResponse;
import judgels.api.contest.contestant.ContestContestant;
import judgels.api.contest.contestant.ContestContestantConfig;
import judgels.api.contest.contestant.ContestContestantState;
import judgels.api.contest.contestant.ContestContestantsResponse;
import judgels.api.contest.module.VirtualModuleConfig;
import judgels.api.profile.Profile;
import judgels.api.user.UsersAddData;
import judgels.api.user.UsersAddResponse;
import judgels.api.user.UsersRemoveData;
import judgels.api.user.UsersRemoveResponse;
import judgels.contest.ContestRoleChecker;
import judgels.contest.ContestStore;
import judgels.contest.log.ContestLogger;
import judgels.contest.module.ContestModuleStore;
import judgels.core.api.AuthHeader;
import judgels.persistence.api.Page;
import judgels.profile.ProfileStore;
import judgels.session.ActorChecker;
import judgels.user.UserBatchEditor;

@Path("/api/v2/contests/{contestJid}/contestants")
public class ContestContestantResource {
    private static final int PAGE_SIZE = 1000;

    @Inject protected ActorChecker actorChecker;
    @Inject protected ContestRoleChecker contestRoleChecker;
    @Inject protected ContestStore contestStore;
    @Inject protected ContestLogger contestLogger;
    @Inject protected ContestContestantRoleChecker contestantRoleChecker;
    @Inject protected ContestContestantStore contestantStore;
    @Inject protected ContestModuleStore moduleStore;
    @Inject protected ProfileStore profileStore;
    @Inject protected UserBatchEditor userBatchEditor;

    @Inject public ContestContestantResource() {}

    @GET
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ContestContestantsResponse getContestants(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("contestJid") String contestJid,
            @QueryParam("page") @DefaultValue("1") int pageNumber) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(contestantRoleChecker.canSupervise(actorJid, contest));

        Page<ContestContestant> contestants = contestantStore.getContestants(contestJid, pageNumber, PAGE_SIZE);

        var userJids = Lists.transform(contestants.getPage(), ContestContestant::getUserJid);
        Map<String, Profile> profilesMap = profileStore.getProfiles(userJids, contest.getBeginTime());

        boolean canManage = contestantRoleChecker.canManage(actorJid, contest);
        ContestContestantConfig config = new ContestContestantConfig.Builder()
                .canManage(canManage)
                .build();
        Optional<VirtualModuleConfig> virtualModuleConfig = moduleStore.getVirtualModuleConfig(contestJid);

        contestLogger.log(contestJid, "OPEN_CONTESTANTS");

        return new ContestContestantsResponse.Builder()
                .data(contestants)
                .profilesMap(profilesMap)
                .config(config)
                .virtualModuleConfig(virtualModuleConfig)
                .build();
    }

    @GET
    @Path("/approved")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ApprovedContestContestantsResponse getApprovedContestants(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("contestJid") String contestJid) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(contestantRoleChecker.canViewApproved(actorJid, contest));

        var userJids = contestantStore.getApprovedContestantJids(contestJid);
        Map<String, Profile> profilesMap = profileStore.getProfiles(userJids, contest.getBeginTime());

        return new ApprovedContestContestantsResponse.Builder()
                .data(userJids)
                .profilesMap(profilesMap)
                .build();
    }

    @GET
    @Path("/approved/count")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public long getApprovedContestantsCount(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("contestJid") String contestJid) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(contestantRoleChecker.canViewApproved(actorJid, contest));

        return contestantStore.getApprovedContestantsCount(contestJid);
    }

    @POST
    @Path("/me")
    @UnitOfWork
    public void registerMyselfAsContestant(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("contestJid") String contestJid) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        Profile profile = profileStore.getProfile(actorJid);
        checkAllowed(contestantRoleChecker.canRegister(actorJid, profile.getRating(), contest));

        contestLogger.log(contestJid, "REGISTER_CONTEST");

        contestantStore.upsertContestant(contestJid, actorJid);
    }

    @DELETE
    @Path("/me")
    @UnitOfWork
    public void unregisterMyselfAsContestant(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("contestJid") String contestJid) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(contestantRoleChecker.canUnregister(actorJid, contest));

        contestLogger.log(contestJid, "UNREGISTER_CONTEST");

        contestantStore.deleteContestant(contestJid, actorJid);
    }

    @GET
    @Path("/me/state")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ContestContestantState getMyContestantState(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("contestJid") String contestJid) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(contestRoleChecker.canView(actorJid, contest));
        Profile profile = profileStore.getProfile(actorJid);

        return contestantRoleChecker.getContestantState(actorJid, profile.getRating(), contest);
    }

    @POST
    @Path("/add")
    @Consumes(APPLICATION_JSON)
    @Produces(APPLICATION_JSON)
    @UnitOfWork
    public UsersAddResponse addContestants(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("contestJid") String contestJid,
            UsersAddData data) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(contestantRoleChecker.canManage(actorJid, contest));

        checkArgument(data.getUsernames().size() <= 1000, "Cannot add more than 1000 users.");

        UsersAddResponse response = userBatchEditor.addUsers(
                data.getUsernames(),
                userJid -> contestantStore.upsertContestant(contestJid, userJid));

        contestLogger.log(contestJid, "ADD_CONTESTANTS");

        return response;
    }

    @POST
    @Path("/remove")
    @Consumes(APPLICATION_JSON)
    @Produces(APPLICATION_JSON)
    @UnitOfWork
    public UsersRemoveResponse removeContestants(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("contestJid") String contestJid,
            UsersRemoveData data) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(contestantRoleChecker.canManage(actorJid, contest));

        checkArgument(data.getUsernames().size() <= 100, "Cannot remove more than 100 users.");

        UsersRemoveResponse response = userBatchEditor.removeUsers(
                data.getUsernames(),
                userJid -> contestantStore.deleteContestant(contestJid, userJid));

        contestLogger.log(contestJid, "REMOVE_CONTESTANTS");

        return response;
    }
}

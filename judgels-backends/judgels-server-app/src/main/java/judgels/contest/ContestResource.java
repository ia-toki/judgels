package judgels.contest;

import static jakarta.ws.rs.core.HttpHeaders.AUTHORIZATION;
import static jakarta.ws.rs.core.MediaType.APPLICATION_JSON;
import static judgels.core.JudgelsRequestChecks.checkAllowed;
import static judgels.core.JudgelsRequestChecks.checkFound;
import static judgels.core.JudgelsRequestChecks.checkNotNegative;
import static judgels.core.JudgelsRequestChecks.checkSlugValid;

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
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import judgels.api.contest.ActiveContestsResponse;
import judgels.api.contest.Contest;
import judgels.api.contest.ContestConfig;
import judgels.api.contest.ContestCreateData;
import judgels.api.contest.ContestDescription;
import judgels.api.contest.ContestRole;
import judgels.api.contest.ContestUpdateData;
import judgels.api.contest.ContestsResponse;
import judgels.contest.contestant.ContestContestantStore;
import judgels.contest.log.ContestLogger;
import judgels.contest.module.ContestModuleStore;
import judgels.core.JudgelsRequestChecks;
import judgels.core.api.AuthHeader;
import judgels.persistence.api.Page;
import judgels.profile.ProfileStore;
import judgels.session.ActorChecker;

@Path("/api/v2/contests")
public class ContestResource {
    private static final int PAGE_SIZE = 20;

    @Inject protected ActorChecker actorChecker;
    @Inject protected ContestRoleChecker contestRoleChecker;
    @Inject protected ContestStore contestStore;
    @Inject protected ContestLogger contestLogger;
    @Inject protected ContestContestantStore contestantStore;
    @Inject protected ContestModuleStore moduleStore;
    @Inject protected ProfileStore profileStore;

    @Inject public ContestResource() {}

    @GET
    @Path("/{contestJid}")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public Contest getContest(
            @HeaderParam(AUTHORIZATION) Optional<AuthHeader> authHeader,
            @PathParam("contestJid") String contestJid) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));

        checkAllowed(contestRoleChecker.canView(actorJid, contest));
        return contest;
    }

    @POST
    @Path("/{contestJid}")
    @Consumes(APPLICATION_JSON)
    @Produces(APPLICATION_JSON)
    @UnitOfWork
    public Contest updateContest(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("contestJid") String contestJid,
            ContestUpdateData data) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));

        checkAllowed(contestRoleChecker.canManage(actorJid, contest));
        checkSlugValid(data.getSlug(), contest.getSlug());
        data.getName().ifPresent(JudgelsRequestChecks::checkNameValid);
        checkNotNegative("duration", data.getDuration());
        contest = contestStore.updateContest(contestJid, data);

        contestLogger.log(contestJid, "UPDATE_CONTEST");

        return contest;
    }

    @GET
    @Path("/slug/{contestSlug}")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public Contest getContestBySlug(
            @HeaderParam(AUTHORIZATION) Optional<AuthHeader> authHeader,
            @PathParam("contestSlug") String contestSlug) {

        String actorJid = actorChecker.check(authHeader);
        // Not a 403, which would tell that the slug exists.
        return checkFound("Contest", contestSlug, contestStore.getContestBySlug(contestSlug)
                .filter(contest -> contestRoleChecker.canView(actorJid, contest)));
    }

    @POST
    @Path("/{contestJid}/virtual")
    @UnitOfWork
    public void startVirtualContest(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("contestJid") String contestJid) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(contestRoleChecker.canStartVirtual(actorJid, contest));

        contestantStore.startVirtualContest(contestJid, actorJid);

        contestLogger.log(contestJid, "START_VIRTUAL_CONTEST");
    }

    @POST
    @Path("/{contestJid}/virtual/reset")
    @UnitOfWork
    public void resetVirtualContest(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("contestJid") String contestJid) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(contestRoleChecker.canResetVirtual(actorJid, contest));

        contestantStore.resetVirtualContest(contestJid);

        contestLogger.log(contestJid, "RESET_VIRTUAL_CONTEST");
    }

    @GET
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ContestsResponse getContests(
            @HeaderParam(AUTHORIZATION) Optional<AuthHeader> authHeader,
            @QueryParam("term") Optional<String> term,
            @QueryParam("page") @DefaultValue("1") int pageNumber) {

        String actorJid = actorChecker.check(authHeader);
        boolean isAdmin = contestRoleChecker.canAdminister(actorJid);

        Optional<String> userJid = isAdmin ? Optional.empty() : Optional.of(actorJid);
        Page<Contest> contests = contestStore.getContests(userJid, term, pageNumber, PAGE_SIZE);

        Map<String, ContestRole> rolesMap = contests.getPage()
                .stream()
                .collect(Collectors.toMap(
                        Contest::getJid,
                        contest -> contestRoleChecker.getRole(actorJid, contest)));

        boolean canAdminister = contestRoleChecker.canAdminister(actorJid);
        ContestConfig config = new ContestConfig.Builder()
                .canAdminister(canAdminister)
                .build();

        return new ContestsResponse.Builder()
                .data(contests)
                .rolesMap(rolesMap)
                .config(config)
                .build();
    }

    @POST
    @Consumes(APPLICATION_JSON)
    @Produces(APPLICATION_JSON)
    @UnitOfWork
    public Contest createContest(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            ContestCreateData data) {

        String actorJid = actorChecker.check(authHeader);
        checkAllowed(contestRoleChecker.canAdminister(actorJid));
        checkSlugValid(data.getSlug());
        data.getName().ifPresent(JudgelsRequestChecks::checkNameValid);
        checkNotNegative("duration", data.getDuration());

        Contest contest = contestStore.createContest(data);
        moduleStore.setUpStyleModule(contest.getJid(), contest.getStyle());

        contestLogger.log(contest.getJid(), "CREATE_CONTEST");

        return contest;
    }

    @GET
    @Path("/active")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ActiveContestsResponse getActiveContests(
            @HeaderParam(AUTHORIZATION) Optional<AuthHeader> authHeader) {

        String actorJid = actorChecker.check(authHeader);
        boolean isAdmin = contestRoleChecker.canAdminister(actorJid);

        Optional<String> userJid = isAdmin ? Optional.empty() : Optional.of(actorJid);
        List<Contest> contests = contestStore.getActiveContests(userJid);

        Map<String, ContestRole> rolesMap = contests
                .stream()
                .collect(Collectors.toMap(
                        Contest::getJid,
                        contest -> contestRoleChecker.getRole(actorJid, contest)));

        return new ActiveContestsResponse.Builder()
                .data(contests)
                .rolesMap(rolesMap)
                .build();
    }

    @GET
    @Path("/{contestJid}/description")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ContestDescription getContestDescription(
            @HeaderParam(AUTHORIZATION) Optional<AuthHeader> authHeader,
            @PathParam("contestJid") String contestJid) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(contestRoleChecker.canView(actorJid, contest));

        contestLogger.log(contest.getJid(), "OPEN_CONTEST");

        String description = contestStore.getContestDescription(contest.getJid());
        return new ContestDescription.Builder()
                .description(description)
                .profilesMap(profileStore.parseProfiles(description))
                .build();
    }

    @PUT
    @Path("/{contestJid}/description")
    @Consumes(APPLICATION_JSON)
    @Produces(APPLICATION_JSON)
    @UnitOfWork
    public ContestDescription updateContestDescription(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("contestJid") String contestJid,
            ContestDescription description) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(contestRoleChecker.canManage(actorJid, contest));

        ContestDescription newDescription = contestStore.updateContestDescription(contest.getJid(), description);

        contestLogger.log(contest.getJid(), "UPDATE_DESCRIPTION");

        return newDescription;
    }
}

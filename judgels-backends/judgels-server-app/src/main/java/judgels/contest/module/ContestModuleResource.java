package judgels.contest.module;

import static jakarta.ws.rs.core.HttpHeaders.AUTHORIZATION;
import static jakarta.ws.rs.core.MediaType.APPLICATION_JSON;
import static judgels.core.JudgelsRequestChecks.checkAllowed;
import static judgels.core.JudgelsRequestChecks.checkFound;
import static judgels.core.JudgelsRequestChecks.checkNotNegative;

import io.dropwizard.hibernate.UnitOfWork;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import java.util.Set;
import judgels.api.contest.Contest;
import judgels.api.contest.module.ContestModuleType;
import judgels.api.contest.module.ContestModulesConfig;
import judgels.contest.ContestRoleChecker;
import judgels.contest.ContestStore;
import judgels.contest.log.ContestLogger;
import judgels.core.api.AuthHeader;
import judgels.profile.ProfileStore;
import judgels.session.ActorChecker;

@Path("/api/v2/contests/{contestJid}/modules")
public class ContestModuleResource {
    @Inject protected ActorChecker actorChecker;
    @Inject protected ContestRoleChecker contestRoleChecker;
    @Inject protected ContestStore contestStore;
    @Inject protected ContestLogger contestLogger;
    @Inject protected ContestModuleStore moduleStore;
    @Inject protected ProfileStore profileStore;

    @Inject public ContestModuleResource() {}

    @GET
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public Set<ContestModuleType> getModules(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("contestJid") String contestJid) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));

        checkAllowed(contestRoleChecker.canView(actorJid, contest));

        contestLogger.log(contestJid, "OPEN_MODULES");

        return moduleStore.getEnabledModules(contest.getJid());
    }

    @PUT
    @Path("/{type}")
    @UnitOfWork
    public void enableModule(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("contestJid") String contestJid,
            @PathParam("type") ContestModuleType type) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));

        checkAllowed(contestRoleChecker.canManage(actorJid, contest));
        moduleStore.enableModule(contest.getJid(), type);

        contestLogger.log(contestJid, "ENABLE_MODULE", type.name());
    }

    @DELETE
    @Path("/{type}")
    @UnitOfWork
    public void disableModule(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("contestJid") String contestJid,
            @PathParam("type") ContestModuleType type) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));

        checkAllowed(contestRoleChecker.canManage(actorJid, contest));
        moduleStore.disableModule(contest.getJid(), type);

        contestLogger.log(contestJid, "DISABLE_MODULE", type.name());
    }

    @GET
    @Path("/config")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ContestModulesConfig getModulesConfig(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("contestJid") String contestJid) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));

        checkAllowed(contestRoleChecker.canSupervise(actorJid, contest));
        ContestModulesConfig config = moduleStore.getConfig(contest.getJid(), contest.getStyle());
        if (config.getEditorial().isPresent()) {
            config = new ContestModulesConfig.Builder()
                    .from(config)
                    .profilesMap(profileStore.parseProfiles(config.getEditorial().get().getPreface().orElse("")))
                    .build();
        }
        return config;
    }

    @PUT
    @Path("/config")
    @Consumes(APPLICATION_JSON)
    @UnitOfWork
    public void setModulesConfig(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("contestJid") String contestJid,
            ContestModulesConfig config) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));

        checkAllowed(contestRoleChecker.canManage(actorJid, contest));
        checkNotNegative("virtual.virtualDuration", config.getVirtual().map(c -> c.getVirtualDuration()));
        checkNotNegative(
                "clarificationTimeLimit.clarificationDuration",
                config.getClarificationTimeLimit().map(c -> c.getClarificationDuration()));
        checkNotNegative(
                "frozenScoreboard.scoreboardFreezeTime",
                config.getFrozenScoreboard().map(c -> c.getFreezeDurationBeforeEndTime()));
        moduleStore.upsertConfig(contest.getJid(), config);

        contestLogger.log(contestJid, "UPDATE_MODULE_CONFIG");
    }
}

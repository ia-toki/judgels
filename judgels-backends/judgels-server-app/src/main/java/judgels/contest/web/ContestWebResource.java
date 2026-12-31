package judgels.contest.web;

import static jakarta.ws.rs.core.HttpHeaders.AUTHORIZATION;
import static jakarta.ws.rs.core.MediaType.APPLICATION_JSON;
import static judgels.core.JudgelsRequestChecks.checkAllowed;
import static judgels.core.JudgelsRequestChecks.checkFound;

import io.dropwizard.hibernate.UnitOfWork;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import java.util.Optional;
import judgels.api.contest.Contest;
import judgels.api.contest.web.ContestWebConfig;
import judgels.api.contest.web.ContestWithWebConfig;
import judgels.contest.ContestRoleChecker;
import judgels.contest.ContestStore;
import judgels.core.api.AuthHeader;
import judgels.session.ActorChecker;

@Path("/api/v2/contest-web")
public class ContestWebResource {
    @Inject protected ActorChecker actorChecker;
    @Inject protected ContestRoleChecker contestRoleChecker;
    @Inject protected ContestStore contestStore;
    @Inject protected ContestWebConfigFetcher webConfigFetcher;

    @Inject public ContestWebResource() {}

    @GET
    @Path("/slug/{contestSlug}/with-config")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ContestWithWebConfig getContestBySlugWithWebConfig(
            @HeaderParam(AUTHORIZATION) Optional<AuthHeader> authHeader,
            @PathParam("contestSlug") String contestSlug) {

        String actorJid = actorChecker.check(authHeader);
        // Not a 403, which would tell that the slug exists.
        Contest contest = checkFound("Contest", contestSlug, contestStore.getContestBySlug(contestSlug)
                .filter(c -> contestRoleChecker.canView(actorJid, c)));
        return new ContestWithWebConfig.Builder()
                .contest(contest)
                .config(webConfigFetcher.fetchConfig(actorJid, contest))
                .build();
    }

    @GET
    @Path("/{contestJid}/with-config")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ContestWithWebConfig getContestByJidWithWebConfig(
            @HeaderParam(AUTHORIZATION) Optional<AuthHeader> authHeader,
            @PathParam("contestJid") String contestJid) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(contestRoleChecker.canView(actorJid, contest));
        return new ContestWithWebConfig.Builder()
                .contest(contest)
                .config(webConfigFetcher.fetchConfig(actorJid, contest))
                .build();
    }

    @GET
    @Path("/{contestJid}/config")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ContestWebConfig getWebConfig(
            @HeaderParam(AUTHORIZATION) Optional<AuthHeader> authHeader,
            @PathParam("contestJid") String contestJid) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(contestRoleChecker.canView(actorJid, contest));
        return webConfigFetcher.fetchConfig(actorJid, contest);
    }

}

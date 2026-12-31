package judgels.contest.announcement;

import static jakarta.ws.rs.core.HttpHeaders.AUTHORIZATION;
import static jakarta.ws.rs.core.MediaType.APPLICATION_JSON;
import static judgels.api.contest.announcement.ContestAnnouncementStatus.PUBLISHED;
import static judgels.core.JudgelsRequestChecks.checkAllowed;
import static judgels.core.JudgelsRequestChecks.checkFound;
import static judgels.core.JudgelsRequestChecks.checkTitleValid;

import com.google.common.collect.Lists;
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
import java.util.Optional;
import judgels.api.contest.Contest;
import judgels.api.contest.announcement.ContestAnnouncement;
import judgels.api.contest.announcement.ContestAnnouncementConfig;
import judgels.api.contest.announcement.ContestAnnouncementData;
import judgels.api.contest.announcement.ContestAnnouncementsResponse;
import judgels.api.profile.Profile;
import judgels.contest.ContestStore;
import judgels.contest.log.ContestLogger;
import judgels.core.api.AuthHeader;
import judgels.persistence.api.Page;
import judgels.profile.ProfileStore;
import judgels.session.ActorChecker;

@Path("/api/v2/contests/{contestJid}/announcements")
public class ContestAnnouncementResource {
    private static final int PAGE_SIZE = 20;

    @Inject protected ActorChecker actorChecker;
    @Inject protected ContestStore contestStore;
    @Inject protected ContestLogger contestLogger;
    @Inject protected ContestAnnouncementRoleChecker announcementRoleChecker;
    @Inject protected ContestAnnouncementStore announcementStore;
    @Inject protected ProfileStore profileStore;

    @Inject public ContestAnnouncementResource() {}

    @GET
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ContestAnnouncementsResponse getAnnouncements(
            @HeaderParam(AUTHORIZATION) Optional<AuthHeader> authHeader,
            @PathParam("contestJid") String contestJid,
            @QueryParam("page") @DefaultValue("1") int pageNumber) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(announcementRoleChecker.canViewPublished(actorJid, contest));

        boolean canSupervise = announcementRoleChecker.canSupervise(actorJid, contest);
        boolean canManage = announcementRoleChecker.canManage(actorJid, contest);
        ContestAnnouncementConfig config = new ContestAnnouncementConfig.Builder()
                .canSupervise(canSupervise)
                .canManage(canManage)
                .build();

        Optional<String> statusFilter = canSupervise ? Optional.empty() : Optional.of(PUBLISHED.name());
        Page<ContestAnnouncement> announcements = announcementStore.getAnnouncements(contestJid, statusFilter, pageNumber, PAGE_SIZE);

        var userJids = Lists.transform(announcements.getPage(), ContestAnnouncement::getUserJid);
        Map<String, Profile> profilesMap = profileStore.getProfiles(userJids, contest.getBeginTime());

        contestLogger.log(contestJid, "OPEN_ANNOUNCEMENTS");

        return new ContestAnnouncementsResponse.Builder()
                .data(announcements)
                .config(config)
                .profilesMap(profilesMap)
                .build();
    }

    @POST
    @Produces(APPLICATION_JSON)
    @Consumes(APPLICATION_JSON)
    @UnitOfWork
    public ContestAnnouncement createAnnouncement(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("contestJid") String contestJid,
            ContestAnnouncementData data) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(announcementRoleChecker.canManage(actorJid, contest));
        checkTitleValid(data.getTitle());
        ContestAnnouncement announcement = announcementStore.createAnnouncement(contestJid, data);

        contestLogger.log(contestJid, "CREATE_ANNOUNCEMENT", announcement.getJid());

        return announcement;
    }

    @PUT
    @Path("/{announcementJid}")
    @Produces(APPLICATION_JSON)
    @Consumes(APPLICATION_JSON)
    @UnitOfWork
    public ContestAnnouncement updateAnnouncement(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("contestJid") String contestJid,
            @PathParam("announcementJid") String announcementJid,
            ContestAnnouncementData data) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(announcementRoleChecker.canManage(actorJid, contest));
        checkFound("Announcement", announcementJid, announcementStore.getAnnouncement(contestJid, announcementJid));
        checkTitleValid(data.getTitle());

        contestLogger.log(contestJid, "UPDATE_ANNOUNCEMENT", announcementJid);

        return announcementStore.updateAnnouncement(contestJid, announcementJid, data);
    }
}

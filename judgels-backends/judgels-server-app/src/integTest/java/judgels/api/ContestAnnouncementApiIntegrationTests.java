package judgels.api;

import static judgels.api.contest.announcement.ContestAnnouncementStatus.DRAFT;
import static judgels.api.contest.announcement.ContestAnnouncementStatus.PUBLISHED;
import static judgels.api.contest.module.ContestModuleType.REGISTRATION;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import judgels.api.contest.Contest;
import judgels.api.contest.announcement.ContestAnnouncement;
import judgels.api.contest.announcement.ContestAnnouncementConfig;
import judgels.api.contest.announcement.ContestAnnouncementData;
import judgels.api.contest.announcement.ContestAnnouncementStatus;
import judgels.api.contest.supervisor.SupervisorManagementPermission;
import judgels.client.ContestAnnouncementClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ContestAnnouncementApiIntegrationTests extends BaseContestApiIntegrationTests {
    private final ContestAnnouncementClient announcementClient = createClient(ContestAnnouncementClient.class);

    private Contest contest;

    @BeforeEach
    void before() {
        contest = buildContestWithRoles()
                .begun()
                .supervisorWithManagementPermissions(SUPERVISOR_A, SupervisorManagementPermission.ANNOUNCEMENT)
                .supervisors(SUPERVISOR_B)
                .modules(REGISTRATION)
                .build();
    }

    @Test
    void create_update_announcement() {
        ContestAnnouncement draft = createAnnouncement("Welcome", DRAFT);
        assertThat(draft.getUserJid()).isEqualTo(supervisorA.getJid());
        assertThat(draft.getTitle()).isEqualTo("Welcome");
        assertThat(draft.getContent()).isEqualTo("Content of Welcome");
        assertThat(draft.getStatus()).isEqualTo(DRAFT);
        assertThat(getAnnouncements(CONTESTANT)).isEmpty();

        ContestAnnouncementData publishedData = new ContestAnnouncementData.Builder()
                .title("Welcome!")
                .content("Good luck")
                .status(PUBLISHED)
                .build();
        ContestAnnouncement published = announcementClient
                .updateAnnouncement(managerToken, contest.getJid(), draft.getJid(), publishedData);
        assertThat(published.getUserJid()).isEqualTo(supervisorA.getJid());
        assertThat(published.getTitle()).isEqualTo("Welcome!");
        assertThat(published.getContent()).isEqualTo("Good luck");
        assertThat(published.getStatus()).isEqualTo(PUBLISHED);
        assertThat(getAnnouncements(CONTESTANT)).containsExactly(published);

        announcementClient.updateAnnouncement(managerToken, contest.getJid(), draft.getJid(),
                new ContestAnnouncementData.Builder().from(publishedData).status(DRAFT).build());
        assertThat(getAnnouncements(CONTESTANT)).isEmpty();
    }

    @Test
    void get_announcements() {
        ContestAnnouncement first = createAnnouncement("First", PUBLISHED);
        ContestAnnouncement draft = createAnnouncement("Draft", DRAFT);
        ContestAnnouncement last = createAnnouncement("Last", PUBLISHED);

        for (String username : List.of(ADMIN, MANAGER, SUPERVISOR_A, SUPERVISOR_B)) {
            assertThat(getAnnouncements(username)).as(username).containsExactly(last, draft, first);
        }
        for (String username : List.of(CONTESTANT, USER, GUEST)) {
            assertThat(getAnnouncements(username)).as(username).containsExactly(last, first);
        }

        assertThat(announcementClient.getAnnouncements(userToken, contest.getJid()).getProfilesMap())
                .containsOnlyKeys(supervisorA.getJid());
    }

    @Test
    void get_announcements__config() {
        for (String username : List.of(ADMIN, MANAGER, SUPERVISOR_A)) {
            assertConfig(username, new ContestAnnouncementConfig.Builder().canSupervise(true).canManage(true).build());
        }
        assertConfig(SUPERVISOR_B, new ContestAnnouncementConfig.Builder().canSupervise(true).canManage(false).build());
        for (String username : List.of(CONTESTANT, USER, GUEST)) {
            assertConfig(
                    username,
                    new ContestAnnouncementConfig.Builder().canSupervise(false).canManage(false).build());
        }
    }

    @Test
    void create_update_announcement__bad_request() {
        ContestAnnouncement announcement = createAnnouncement("Welcome", DRAFT);

        for (String title : List.of("", "a".repeat(256))) {
            assertBadRequest(() -> createAnnouncement(title, PUBLISHED))
                    .hasMessageContaining("The title must contain between 1 and 255 characters.");
            assertBadRequest(() -> announcementClient.updateAnnouncement(
                    managerToken,
                    contest.getJid(),
                    announcement.getJid(),
                    new ContestAnnouncementData.Builder()
                            .title(title)
                            .content("Good luck")
                            .status(PUBLISHED)
                            .build()))
                    .hasMessageContaining("The title must contain between 1 and 255 characters.");
        }

        assertThat(getAnnouncements(MANAGER)).containsExactly(announcement);
    }

    @Test
    void update_announcement__not_found() {
        ContestAnnouncement announcement = createAnnouncement("Welcome", DRAFT);
        Contest otherContest = buildContestWithRoles().build();

        assertNotFound(() -> announcementClient.updateAnnouncement(
                managerToken,
                otherContest.getJid(),
                announcement.getJid(),
                new ContestAnnouncementData.Builder()
                        .title("Welcome!")
                        .content("Good luck")
                        .status(PUBLISHED)
                        .build()))
                .hasMessageContaining("Announcement '" + announcement.getJid() + "' not found.");

        assertThat(getAnnouncements(MANAGER)).containsExactly(announcement);
    }

    @Test
    void create_update_announcement__access() {
        ContestAnnouncementData data = new ContestAnnouncementData.Builder()
                .title("title")
                .content("content")
                .status(PUBLISHED)
                .build();
        String announcementJid = announcementClient.createAnnouncement(managerToken, contest.getJid(), data).getJid();

        assertAccess(
                token -> announcementClient.createAnnouncement(token, contest.getJid(), data),
                token -> announcementClient.updateAnnouncement(token, contest.getJid(), announcementJid, data))
                .unauthorized(GUEST)
                .forbidden(SUPERVISOR_B, CONTESTANT, USER)
                .permitted(ADMIN, MANAGER, SUPERVISOR_A);
    }

    @Test
    void get_announcements__access() {
        disableModule(contest, REGISTRATION);

        AccessAssert getAnnouncements = assertAccess(
                token -> announcementClient.getAnnouncements(token, contest.getJid()));

        getAnnouncements
                .forbidden(USER, GUEST)
                .permitted(ADMIN, MANAGER, SUPERVISOR_A, SUPERVISOR_B, CONTESTANT);

        enableModule(contest, REGISTRATION);
        getAnnouncements.permitted(USER, GUEST);
    }

    private void assertConfig(String username, ContestAnnouncementConfig config) {
        assertThat(announcementClient.getAnnouncements(tokenOf(username), contest.getJid()).getConfig())
                .as(username)
                .isEqualTo(config);
    }

    private List<ContestAnnouncement> getAnnouncements(String username) {
        return announcementClient.getAnnouncements(tokenOf(username), contest.getJid()).getData().getPage();
    }

    private ContestAnnouncement createAnnouncement(String title, ContestAnnouncementStatus status) {
        return announcementClient.createAnnouncement(
                supervisorAToken,
                contest.getJid(),
                new ContestAnnouncementData.Builder()
                        .title(title)
                        .content("Content of " + title)
                        .status(status)
                        .build());
    }
}

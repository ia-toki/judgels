package judgels.api;

import static judgels.api.contest.ContestErrors.SLUG_ALREADY_EXISTS;
import static judgels.api.contest.module.ContestModuleType.HIDDEN;
import static judgels.api.contest.module.ContestModuleType.REGISTRATION;
import static judgels.api.contest.module.ContestModuleType.VIRTUAL;
import static org.assertj.core.api.Assertions.assertThat;

import com.google.common.collect.Lists;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import judgels.api.contest.Contest;
import judgels.api.contest.ContestCreateData;
import judgels.api.contest.ContestDescription;
import judgels.api.contest.ContestRole;
import judgels.api.contest.ContestStyle;
import judgels.api.contest.ContestUpdateData;
import judgels.api.contest.module.ContestModulesConfig;
import judgels.api.contest.module.IcpcStyleModuleConfig;
import judgels.api.contest.module.TrocStyleModuleConfig;
import judgels.client.ContestClient.GetContestsParams;
import org.junit.jupiter.api.Test;

class ContestApiIntegrationTests extends BaseContestApiIntegrationTests {
    @Test
    void create_update_get_contest() {
        Contest contest = contestClient.createContest(adminToken, new ContestCreateData.Builder()
                .slug("contest-a")
                .build());

        assertThat(contest.getSlug()).isEqualTo("contest-a");
        assertThat(contest.getName()).isEqualTo("contest-a");
        assertThat(contest.getStyle()).isEqualTo(ContestStyle.ICPC);
        assertThat(contest.getBeginTime()).isEqualTo(Instant.parse("2100-01-01T00:00:00Z"));
        assertThat(contest.getDuration()).isEqualTo(Duration.ofHours(5));
        assertThat(moduleClient.getModulesConfig(adminToken, contest.getJid()).getIcpcStyle())
                .contains(new IcpcStyleModuleConfig.Builder().build());
        assertThat(contestClient.getContest(adminToken, contest.getJid())).isEqualTo(contest);
        assertThat(contestClient.getContestBySlug(adminToken, "contest-a")).isEqualTo(contest);

        contest = contestClient.updateContest(adminToken, contest.getJid(), new ContestUpdateData.Builder()
                .slug("contest-new")
                .name("New Contest")
                .style(ContestStyle.IOI)
                .beginTime(Instant.ofEpochSecond(42))
                .duration(Duration.ofHours(5))
                .build());

        assertThat(contest.getSlug()).isEqualTo("contest-new");
        assertThat(contest.getName()).isEqualTo("New Contest");
        assertThat(contest.getStyle()).isEqualTo(ContestStyle.IOI);
        assertThat(contest.getBeginTime()).isEqualTo(Instant.ofEpochSecond(42));
        assertThat(contest.getDuration()).isEqualTo(Duration.ofHours(5));
        assertThat(contestClient.getContest(adminToken, contest.getJid())).isEqualTo(contest);
        assertThat(contestClient.getContestBySlug(adminToken, "contest-new")).isEqualTo(contest);
        assertNotFound(() -> contestClient.getContestBySlug(adminToken, "contest-a"))
                .hasMessageContaining("Contest 'contest-a' not found.");
    }

    @Test
    void create_contest__with_all_fields() {
        Instant beginTime = Instant.ofEpochSecond(42);
        Contest contest = contestClient.createContest(adminToken, new ContestCreateData.Builder()
                .slug("contest-a")
                .name("Contest A")
                .style(ContestStyle.TROC)
                .beginTime(beginTime)
                .duration(Duration.ofHours(3))
                .build());

        assertThat(contest.getSlug()).isEqualTo("contest-a");
        assertThat(contest.getName()).isEqualTo("Contest A");
        assertThat(contest.getStyle()).isEqualTo(ContestStyle.TROC);
        assertThat(contest.getBeginTime()).isEqualTo(beginTime);
        assertThat(contest.getDuration()).isEqualTo(Duration.ofHours(3));
        assertThat(contestClient.getContest(adminToken, contest.getJid())).isEqualTo(contest);

        // The default penalty of TROC differs from that of ICPC, so this fails if the ICPC module is set up instead.
        ContestModulesConfig config = moduleClient.getModulesConfig(adminToken, contest.getJid());
        assertThat(config.getTrocStyle()).contains(new TrocStyleModuleConfig.Builder().build());
        assertThat(config.getIcpcStyle()).isEmpty();
    }

    @Test
    void update_get_contest_description() {
        Contest contest = createContest();
        assertThat(contestClient.getContestDescription(adminToken, contest.getJid()).getDescription()).isEmpty();

        ContestDescription description = new ContestDescription.Builder().description("This is open contest").build();
        assertThat(contestClient.updateContestDescription(adminToken, contest.getJid(), description))
                .isEqualTo(description);
        assertThat(contestClient.getContestDescription(adminToken, contest.getJid())).isEqualTo(description);
    }

    @Test
    void get_contest__not_found() {
        assertNotFound(() -> contestClient.getContest(adminToken, "bogus"))
                .hasMessageContaining("Contest 'bogus' not found.");
        assertNotFound(() -> contestClient.getContestBySlug(adminToken, "bogus"))
                .hasMessageContaining("Contest 'bogus' not found.");
        assertNotFound(() -> contestClient.getContestDescription(adminToken, "bogus"))
                .hasMessageContaining("Contest 'bogus' not found.");
    }

    @Test
    void create_update_contest__bad_request() {
        createContest("contest-a");
        Contest contestB = createContest("contest-b");

        assertBadRequest(() -> createContest("contest-a"))
                .hasFieldOrPropertyWithValue("type", SLUG_ALREADY_EXISTS)
                .hasMessageContaining("Contest slug 'contest-a' already exists.");
        assertBadRequest(() -> contestClient.updateContest(
                adminToken,
                contestB.getJid(),
                new ContestUpdateData.Builder().slug("contest-a").build()))
                .hasFieldOrPropertyWithValue("type", SLUG_ALREADY_EXISTS)
                .hasMessageContaining("Contest slug 'contest-a' already exists.");

        assertBadRequest(() -> createContest("bad slug!"))
                .hasMessageContaining("Invalid slug: 'bad slug!'");
        assertBadRequest(() -> contestClient.updateContest(
                adminToken,
                contestB.getJid(),
                new ContestUpdateData.Builder().slug("").build()))
                .hasMessageContaining("Invalid slug: ''");

        assertBadRequest(() -> contestClient.updateContest(
                adminToken,
                contestB.getJid(),
                new ContestUpdateData.Builder().duration(Duration.ofSeconds(-1)).build()))
                .hasMessageContaining("Field 'duration' cannot be negative.");

        assertThat(contestClient.getContest(adminToken, contestB.getJid())).isEqualTo(contestB);
    }

    @Test
    void get_contests() {
        Contest contestA = buildContest()
                .beginTime(Instant.now().plus(Duration.ofSeconds(50)))
                .managers(MANAGER)
                .contestants(CONTESTANT_A, USER)
                .build();
        Contest contestB = buildContest()
                .beginTime(Instant.now().plus(Duration.ofSeconds(40)))
                .managers(MANAGER)
                .supervisors(SUPERVISOR, USER)
                .contestants(CONTESTANT_A, CONTESTANT_B)
                .build();
        Contest hiddenContest = buildContest()
                .beginTime(Instant.now().plus(Duration.ofSeconds(30)))
                .modules(HIDDEN)
                .managers(MANAGER, USER)
                .supervisors(SUPERVISOR)
                .contestants(CONTESTANT_A, CONTESTANT_B, USER)
                .build();
        Contest publicContest = buildContest()
                .beginTime(Instant.now().plus(Duration.ofSeconds(20)))
                .modules(REGISTRATION)
                .managers(MANAGER)
                .supervisors(SUPERVISOR)
                .build();
        Contest privateContest = buildContest()
                .beginTime(Instant.now().plus(Duration.ofSeconds(10)))
                .build();

        assertContests(ADMIN, contestA, contestB, hiddenContest, publicContest, privateContest);
        assertContests(MANAGER, contestA, contestB, hiddenContest, publicContest);
        assertContests(SUPERVISOR, contestB, publicContest);
        assertContests(CONTESTANT_A, contestA, contestB, publicContest);
        assertContests(CONTESTANT_B, contestB, publicContest);
        assertContests(GUEST, publicContest);

        assertThat(contestClient.getContests(adminToken, null).getConfig().getCanAdminister()).isTrue();
        assertThat(contestClient.getContests(managerToken, null).getConfig().getCanAdminister()).isFalse();

        assertRoles(USER, Map.of(
                contestA.getJid(), ContestRole.CONTESTANT,
                contestB.getJid(), ContestRole.SUPERVISOR,
                hiddenContest.getJid(), ContestRole.MANAGER,
                publicContest.getJid(), ContestRole.NONE));
        assertRoles(ADMIN, Map.of(
                contestA.getJid(), ContestRole.ADMIN,
                contestB.getJid(), ContestRole.ADMIN,
                hiddenContest.getJid(), ContestRole.ADMIN,
                publicContest.getJid(), ContestRole.ADMIN,
                privateContest.getJid(), ContestRole.ADMIN));
    }

    @Test
    void get_contests__with_term_filter() {
        Contest contestA = createContest("osn-2025", "National Olympiad");
        Contest contestB = createContest("final-round", "Final of osn");
        createContest("weekly", "Weekly Contest");

        assertThat(searchContests("osn")).containsExactlyInAnyOrder(contestA, contestB);
        assertThat(searchContests("Olympiad")).containsExactly(contestA);
        assertThat(searchContests("bogus")).isEmpty();
    }

    @Test
    void get_active_contests() {
        Contest contest = buildContest()
                .beginTime(Instant.now().plus(Duration.ofHours(1)))
                .modules(REGISTRATION)
                .build();
        assertThat(contestClient.getActiveContests(userToken).getData()).containsExactly(contest);

        contest = beginContest(contest);
        assertThat(contestClient.getActiveContests(userToken).getData()).containsExactly(contest);

        endContest(contest);
        assertThat(contestClient.getActiveContests(userToken).getData()).isEmpty();
        assertThat(contestClient.getContests(userToken, null).getData().getPage()).hasSize(1);
    }

    @Test
    void start_virtual_contest__forbidden() {
        Contest contest = createContestWithRoles();
        AccessAssert startVirtualContest = assertAccess(
                token -> contestClient.startVirtualContest(token, contest.getJid()));

        startVirtualContest.forbidden(ADMIN, MANAGER, SUPERVISOR, CONTESTANT, USER);

        enableModule(contest, VIRTUAL);
        startVirtualContest.forbidden(CONTESTANT);

        endContest(contest);
        startVirtualContest.forbidden(CONTESTANT);

        beginContest(contest);
        startVirtualContest.permitted(CONTESTANT);
        startVirtualContest.forbidden(CONTESTANT);
    }

    @Test
    void create_contest__access() {
        assertAccess(token -> contestClient.createContest(token, new ContestCreateData.Builder()
                .slug(randomString())
                .build()))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);
    }

    @Test
    void get_contest__access() {
        Contest contest = createContestWithRoles();
        AccessAssert getContest = assertAccess(
                token -> contestClient.getContest(token, contest.getJid()),
                token -> contestClient.getContestDescription(token, contest.getJid()));
        AccessAssert getContestBySlug = assertAccess(
                token -> contestClient.getContestBySlug(token, contest.getSlug()));

        getContest
                .forbidden(USER, GUEST)
                .permitted(ADMIN, MANAGER, SUPERVISOR, CONTESTANT);
        getContestBySlug
                .notFound(USER, GUEST)
                .permitted(ADMIN, MANAGER, SUPERVISOR, CONTESTANT);

        enableModule(contest, REGISTRATION);
        getContest.permitted(ADMIN, MANAGER, SUPERVISOR, CONTESTANT, USER, GUEST);
        getContestBySlug.permitted(ADMIN, MANAGER, SUPERVISOR, CONTESTANT, USER, GUEST);

        enableModule(contest, HIDDEN);
        getContest
                .forbidden(SUPERVISOR, CONTESTANT, USER, GUEST)
                .permitted(ADMIN, MANAGER);
        getContestBySlug
                .notFound(SUPERVISOR, CONTESTANT, USER, GUEST)
                .permitted(ADMIN, MANAGER);
    }

    @Test
    void get_contest__access__without_role() {
        Contest contest = createContest();

        assertAccess(
                token -> contestClient.getContest(token, contest.getJid()),
                token -> contestClient.getContestDescription(token, contest.getJid()))
                .forbidden(MANAGER, SUPERVISOR, CONTESTANT, USER, GUEST)
                .permitted(ADMIN);
    }

    @Test
    void update_contest_reset_virtual_contest__access() {
        assertAccessToUpdate(createContestWithRoles())
                .unauthorized(GUEST)
                .forbidden(SUPERVISOR, CONTESTANT, USER)
                .permitted(ADMIN, MANAGER);

        assertAccessToUpdate(createContest())
                .unauthorized(GUEST)
                .forbidden(MANAGER, SUPERVISOR, CONTESTANT, USER)
                .permitted(ADMIN);
    }

    @Test
    void start_virtual_contest__access() {
        Contest contest = createContestWithRoles();
        enableModule(contest, VIRTUAL);
        beginContest(contest);

        assertAccess(token -> contestClient.startVirtualContest(token, contest.getJid()))
                .unauthorized(GUEST)
                .forbidden(ADMIN, MANAGER, SUPERVISOR, USER)
                .permitted(CONTESTANT);
    }

    private Contest createContest(String slug, String name) {
        return contestClient.createContest(adminToken, new ContestCreateData.Builder()
                .slug(slug)
                .name(name)
                .build());
    }

    private List<Contest> searchContests(String term) {
        var params = new GetContestsParams();
        params.term = term;
        return contestClient.getContests(adminToken, params).getData().getPage();
    }

    /** Checks the contests that the user sees, which are all active. Active contests are listed soonest first. */
    private void assertContests(String username, Contest... contests) {
        assertThat(contestClient.getContests(tokenOf(username), null).getData().getPage())
                .as(username)
                .containsExactly(contests);
        assertThat(contestClient.getActiveContests(tokenOf(username)).getData())
                .as(username)
                .containsExactlyElementsOf(Lists.reverse(List.of(contests)));
    }

    private void assertRoles(String username, Map<String, ContestRole> rolesMap) {
        assertThat(contestClient.getContests(tokenOf(username), null).getRolesMap()).isEqualTo(rolesMap);
        assertThat(contestClient.getActiveContests(tokenOf(username)).getRolesMap()).isEqualTo(rolesMap);
    }

    private AccessAssert assertAccessToUpdate(Contest contest) {
        return assertAccess(
                token -> contestClient.updateContest(
                        token,
                        contest.getJid(),
                        new ContestUpdateData.Builder().build()),
                token -> contestClient.updateContestDescription(
                        token,
                        contest.getJid(),
                        new ContestDescription.Builder().description("description").build()),
                token -> contestClient.resetVirtualContest(token, contest.getJid()));
    }
}

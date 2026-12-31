package judgels.api;

import static judgels.api.user.role.UserRole.CONTEST_ADMIN;
import static judgels.api.user.role.UserRole.PROBLEM_ADMIN;
import static judgels.api.user.role.UserRole.PROBLEM_WRITER;
import static judgels.api.user.role.UserRole.SUPERADMIN;
import static judgels.api.user.role.UserRole.SYSTEM_ADMIN;
import static judgels.api.user.role.UserRole.TRAINING_ADMIN;
import static org.assertj.core.api.Assertions.assertThat;

import com.google.common.collect.Lists;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import judgels.BaseJudgelsApiIntegrationTests;
import judgels.api.session.Credentials;
import judgels.api.user.User;
import judgels.api.user.role.UserRole;
import judgels.api.user.role.UserRolesAddData;
import judgels.api.user.role.UserRolesRemoveData;
import judgels.api.user.role.UserWithRoles;
import judgels.client.SessionClient;
import judgels.client.UserRoleClient;
import judgels.client.UserRoleClient.GetRolesParams;
import judgels.client.UserWebClient;
import judgels.persistence.api.Page;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class UserRoleApiIntegrationTests extends BaseJudgelsApiIntegrationTests {
    private static final Set<UserRole> ADMIN_ROLES = Set.of(SYSTEM_ADMIN, PROBLEM_ADMIN, CONTEST_ADMIN, TRAINING_ADMIN);

    private final UserRoleClient roleClient = createClient(UserRoleClient.class);
    private final UserWebClient webClient = createClient(UserWebClient.class);

    private static User systemAdmin;
    private static User problemAdmin;
    private static User problemWriter;

    @BeforeAll
    static void setUpUsersWithRoles() {
        systemAdmin = createUser("system_admin");
        problemAdmin = createUser("problem_admin");
        problemWriter = createUser("problem_writer");
        getToken(systemAdmin);
        getToken(problemAdmin);
        getToken(problemWriter);
    }

    @AfterEach
    void deleteGrantedRoles() {
        executeSql("DELETE FROM judgels_user_role WHERE userJid <> ? AND role <> 'SUPERADMIN'", admin.getJid());
    }

    @Test
    void add_get_roles() {
        String superadminJid = getSuperadminJid();

        User andi = createUser("andi");
        User budi = createUser("budi");

        assertThat(getRoles(ADMIN, superadminJid, admin.getJid())).containsExactly(
                userWithRoles(admin.getJid(), ADMIN_ROLES));

        var addResponse = roleClient.addRoles(adminToken, new UserRolesAddData.Builder()
                .addUsernames("andi", "budi", "bogus")
                .addRoles(CONTEST_ADMIN)
                .build());
        assertThat(addResponse.getAddedProfilesMap()).containsOnlyKeys("andi", "budi");
        assertThat(addResponse.getAlreadyAddedProfilesMap()).isEmpty();
        assertThat(addResponse.getUnknownUsernames()).containsExactly("bogus");

        // Adding grants roles on top of the ones already held.
        addResponse = roleClient.addRoles(adminToken, new UserRolesAddData.Builder()
                .addUsernames("budi")
                .addRoles(CONTEST_ADMIN, TRAINING_ADMIN, PROBLEM_WRITER)
                .build());
        assertThat(addResponse.getAddedProfilesMap()).containsOnlyKeys("budi");
        assertThat(addResponse.getAlreadyAddedProfilesMap()).isEmpty();

        // A user is already added only when they hold all the given roles.
        addResponse = roleClient.addRoles(adminToken, new UserRolesAddData.Builder()
                .addUsernames("budi")
                .addRoles(TRAINING_ADMIN, PROBLEM_WRITER)
                .build());
        assertThat(addResponse.getAddedProfilesMap()).isEmpty();
        assertThat(addResponse.getAlreadyAddedProfilesMap()).containsOnlyKeys("budi");
        assertThat(addResponse.getUnknownUsernames()).isEmpty();

        assertThat(getRoles(ADMIN, andi.getJid(), budi.getJid())).containsExactly(
                userWithRoles(budi.getJid(), Set.of(CONTEST_ADMIN, TRAINING_ADMIN, PROBLEM_WRITER)),
                userWithRoles(andi.getJid(), Set.of(CONTEST_ADMIN)));
    }

    @Test
    void get_roles__with_role_filter() {
        User eka = createUser("eka");
        User fani = createUser("fani");
        grantProblemWriter(eka);
        grantRoles(fani, CONTEST_ADMIN);
        grantProblemWriter(fani);

        assertThat(getRoles(ADMIN, ADMIN_ROLES, eka.getJid(), fani.getJid())).containsExactly(
                userWithRoles(fani.getJid(), Set.of(CONTEST_ADMIN, PROBLEM_WRITER)));
        assertThat(getRoles(ADMIN, Set.of(PROBLEM_WRITER), eka.getJid(), fani.getJid())).containsExactly(
                userWithRoles(fani.getJid(), Set.of(CONTEST_ADMIN, PROBLEM_WRITER)),
                userWithRoles(eka.getJid(), Set.of(PROBLEM_WRITER)));
    }

    @Test
    void get_roles__paged() {
        List<String> writerJids = new ArrayList<>();
        for (int i = 0; i < 21; i++) {
            User writer = createUser("writer" + i);
            grantProblemWriter(writer);
            writerJids.add(writer.getJid());
        }

        var params = new GetRolesParams();
        params.role = Set.of(PROBLEM_WRITER);
        Page<UserWithRoles> page1 = roleClient.getRoles(adminToken, params).getData();
        params.page = 2;
        Page<UserWithRoles> page2 = roleClient.getRoles(adminToken, params).getData();

        assertThat(page1.getTotalCount()).isGreaterThanOrEqualTo(21);
        assertThat(Lists.transform(page1.getPage(), UserWithRoles::getUserJid))
                .isEqualTo(Lists.reverse(writerJids.subList(1, 21)));
        assertThat(page2.getPage().get(0).getUserJid()).isEqualTo(writerJids.get(0));
    }

    @Test
    void get_roles__with_term_filter() {
        User hana = createUser("hana");
        User hani = createUser("hani");
        User joko = createUser("joko");
        grantProblemWriter(hana);
        grantProblemWriter(hani);
        grantProblemWriter(joko);

        var params = new GetRolesParams();
        params.role = Set.of(PROBLEM_WRITER);
        params.term = "han";
        Page<UserWithRoles> page = roleClient.getRoles(adminToken, params).getData();

        assertThat(page.getTotalCount()).isEqualTo(2);
        assertThat(Lists.transform(page.getPage(), UserWithRoles::getUserJid))
                .containsExactly(hani.getJid(), hana.getJid());
        assertThat(Lists.transform(page.getPage(), UserWithRoles::getUserJid)).doesNotContain(joko.getJid());
    }

    @Test
    void add_remove_get_roles__as_problem_admin() {
        User pia = createUser("pia");
        String piaToken = getToken(pia);
        grantRoles(pia, PROBLEM_ADMIN);

        User cici = createUser("cici");
        String ciciToken = getToken(cici);
        grantRoles(cici, CONTEST_ADMIN);

        roleClient.addRoles(piaToken, new UserRolesAddData.Builder()
                .addUsernames("cici")
                .addRoles(PROBLEM_WRITER)
                .build());

        assertThat(getRoles("pia", pia.getJid(), cici.getJid())).containsExactly(
                userWithRoles(cici.getJid(), Set.of(PROBLEM_WRITER)));

        roleClient.removeRoles(piaToken, removeData("cici", PROBLEM_WRITER));
        assertThat(getRoles("pia", cici.getJid())).isEmpty();
        assertThat(webClient.getWebConfig(ciciToken).getRoles()).containsExactly(CONTEST_ADMIN);
    }

    @Test
    void add_remove_get_roles__as_system_admin() {
        User sam = createUser("sam");
        String samToken = getToken(sam);
        grantRoles(sam, SYSTEM_ADMIN);

        User dodi = createUser("dodi");
        String dodiToken = getToken(dodi);
        grantProblemWriter(dodi);

        assertThat(getRoles("sam", dodi.getJid())).isEmpty();
        roleClient.addRoles(samToken, addData(dodi, CONTEST_ADMIN));
        assertThat(getRoles("sam", dodi.getJid())).containsExactly(
                userWithRoles(dodi.getJid(), Set.of(CONTEST_ADMIN)));
        assertThat(webClient.getWebConfig(dodiToken).getRoles()).containsExactlyInAnyOrder(
                CONTEST_ADMIN, PROBLEM_WRITER);

        roleClient.removeRoles(samToken, removeData("dodi", CONTEST_ADMIN));
        assertThat(webClient.getWebConfig(dodiToken).getRoles()).containsExactly(PROBLEM_WRITER);
    }

    @Test
    void add_roles__to_superadmin() {
        var addResponse = roleClient.addRoles(adminToken, new UserRolesAddData.Builder()
                .addUsernames("superadmin")
                .addRoles(CONTEST_ADMIN, PROBLEM_WRITER)
                .build());
        assertThat(addResponse.getAddedProfilesMap()).isEmpty();
        assertThat(addResponse.getAlreadyAddedProfilesMap()).containsOnlyKeys("superadmin");
        assertThat(getRoles(ADMIN, Set.of(CONTEST_ADMIN, PROBLEM_WRITER), getSuperadminJid())).isEmpty();
    }

    @Test
    void remove_roles() {
        User lala = createUser("lala");
        User lili = createUser("lili");
        createUser("lulu");
        roleClient.addRoles(adminToken, new UserRolesAddData.Builder()
                .addUsernames("lala", "lili")
                .addRoles(CONTEST_ADMIN, PROBLEM_WRITER)
                .build());
        roleClient.addRoles(adminToken, addData(lili, TRAINING_ADMIN));

        // A user is removed when they hold any of the given roles, and keeps their other roles.
        var removeResponse = roleClient.removeRoles(adminToken, new UserRolesRemoveData.Builder()
                .addUsernames("lala", "lili", "lulu", "superadmin", "bogus")
                .addRoles(PROBLEM_WRITER, TRAINING_ADMIN)
                .build());
        assertThat(removeResponse.getRemovedProfilesMap()).containsOnlyKeys("lala", "lili");
        assertThat(removeResponse.getNotMemberUsernames()).containsExactly("lulu", "superadmin");
        assertThat(removeResponse.getUnknownUsernames()).containsExactly("bogus");

        assertThat(getRoles(ADMIN, lala.getJid(), lili.getJid())).containsExactlyInAnyOrder(
                userWithRoles(lala.getJid(), Set.of(CONTEST_ADMIN)),
                userWithRoles(lili.getJid(), Set.of(CONTEST_ADMIN)));
    }

    @Test
    void remove_roles__bad_request() {
        assertBadRequest(() -> roleClient.removeRoles(adminToken, removeData("superadmin", SUPERADMIN)))
                .hasMessageContaining("Cannot remove SUPERADMIN.");
        assertBadRequest(() -> roleClient.removeRoles(adminToken, removeData("superadmin")))
                .hasMessageContaining("No role given.");
    }

    @Test
    void remove_roles__forbidden() {
        User lolo = createUser("lolo");
        roleClient.addRoles(adminToken, addData(lolo, SYSTEM_ADMIN));

        assertForbidden(() -> roleClient.removeRoles(adminToken, new UserRolesRemoveData.Builder()
                .addUsernames(lolo.getUsername(), admin.getUsername())
                .addRoles(SYSTEM_ADMIN)
                .build()));

        assertThat(getRoles(ADMIN, lolo.getJid(), admin.getJid())).containsExactly(
                userWithRoles(lolo.getJid(), Set.of(SYSTEM_ADMIN)),
                userWithRoles(admin.getJid(), ADMIN_ROLES));
    }

    @Test
    void add_roles__bad_request() {
        User caca = createUser("caca");

        assertBadRequest(() -> roleClient.addRoles(adminToken, new UserRolesAddData.Builder()
                .addUsernames("caca")
                .addRoles(SUPERADMIN)
                .build()))
                .hasMessageContaining("Cannot grant SUPERADMIN.");

        assertThat(getRoles(ADMIN, caca.getJid())).isEmpty();
    }

    @Test
    void get_roles__access() {
        grantEachRole();

        assertAccess(token -> roleClient.getRoles(token, new GetRolesParams()))
                .unauthorized(GUEST)
                .forbidden("problem_writer", USER)
                .permitted("superadmin", ADMIN, "system_admin", "problem_admin");

        var params = new GetRolesParams();
        params.role = Set.of(PROBLEM_WRITER);
        assertAccess(token -> roleClient.getRoles(token, params))
                .unauthorized(GUEST)
                .forbidden("system_admin", "problem_writer", USER)
                .permitted("superadmin", ADMIN, "problem_admin");

        assertForbidden(() -> getRoles(ADMIN, Set.of(SUPERADMIN)));
    }

    @Test
    void add_remove_roles__access() {
        User target = createUser("target");
        grantEachRole();

        assertAccessToAddAndRemoveRole(target, UserRole.CONTEST_ADMIN)
                .unauthorized(GUEST)
                .forbidden("problem_admin", "problem_writer", USER)
                .permitted("superadmin", ADMIN, "system_admin");
        assertAccessToAddAndRemoveRole(target, UserRole.PROBLEM_WRITER)
                .unauthorized(GUEST)
                .forbidden("system_admin", "problem_writer", USER)
                .permitted("superadmin", ADMIN, "problem_admin");
    }

    private static void grantEachRole() {
        grantRoles(systemAdmin, SYSTEM_ADMIN);
        grantRoles(problemAdmin, PROBLEM_ADMIN);
        grantRoles(problemWriter, PROBLEM_WRITER);
    }

    private List<UserWithRoles> getRoles(String username, String... userJids) {
        return getRoles(username, Set.of(), userJids);
    }

    private List<UserWithRoles> getRoles(String username, Set<UserRole> roles, String... userJids) {
        var params = new GetRolesParams();
        params.role = roles;

        Set<String> jids = Set.of(userJids);
        return roleClient.getRoles(tokenOf(username), params).getData().getPage()
                .stream()
                .filter(u -> jids.contains(u.getUserJid()))
                .toList();
    }

    private String getSuperadminJid() {
        return createClient(SessionClient.class)
                .logIn(Credentials.of("superadmin", "superadmin"))
                .getUserJid();
    }

    private static UserWithRoles userWithRoles(String userJid, Set<UserRole> roles) {
        return new UserWithRoles.Builder().userJid(userJid).roles(roles).build();
    }

    private AccessAssert assertAccessToAddAndRemoveRole(User user, UserRole role) {
        return assertAccess(
                token -> roleClient.addRoles(token, addData(user, role)),
                token -> roleClient.removeRoles(token, removeData(user.getUsername(), role)));
    }

    private static UserRolesAddData addData(User user, UserRole role) {
        return new UserRolesAddData.Builder().addUsernames(user.getUsername()).addRoles(role).build();
    }

    private static UserRolesRemoveData removeData(String username, UserRole... roles) {
        return new UserRolesRemoveData.Builder().addUsernames(username).addRoles(roles).build();
    }
}

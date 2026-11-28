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
import judgels.api.user.role.UserWithRoles;
import judgels.client.SessionClient;
import judgels.client.UserRoleClient;
import judgels.client.UserRoleClient.GetRolesParams;
import judgels.client.UserWebClient;
import judgels.persistence.api.Page;
import org.junit.jupiter.api.Test;

public class UserRoleApiIntegrationTests extends BaseJudgelsApiIntegrationTests {
    private static final Set<UserRole> ADMIN_ROLES = Set.of(SYSTEM_ADMIN, PROBLEM_ADMIN, CONTEST_ADMIN, TRAINING_ADMIN);

    private final UserRoleClient userRoleClient = createClient(UserRoleClient.class);
    private final UserWebClient userWebClient = createClient(UserWebClient.class);

    @Test
    void add_set_get_roles() {
        String superadminJid = getSuperadminJid();

        User andi = createUser("andi");
        User budi = createUser("budi");

        assertThat(getRoles(adminToken, superadminJid, admin.getJid())).containsExactly(
                userWithRoles(admin.getJid(), ADMIN_ROLES));
        assertForbidden(() -> getRoles(adminToken, Set.of(SUPERADMIN)));

        // Unknown usernames are left out of the response.
        assertThat(userRoleClient.addRoles(adminToken, new UserRolesAddData.Builder()
                .addUsernames("andi", "budi", "nonexistent")
                .addRoles(CONTEST_ADMIN)
                .build()).getAddedUserProfilesMap()).containsOnlyKeys("andi", "budi");

        // Adding grants roles on top of the ones already held.
        userRoleClient.addRoles(adminToken, new UserRolesAddData.Builder()
                .addUsernames("budi")
                .addRoles(TRAINING_ADMIN, PROBLEM_WRITER)
                .build());

        assertThat(getRoles(adminToken, andi.getJid(), budi.getJid())).containsExactlyInAnyOrder(
                userWithRoles(andi.getJid(), Set.of(CONTEST_ADMIN)),
                userWithRoles(budi.getJid(), Set.of(CONTEST_ADMIN, TRAINING_ADMIN, PROBLEM_WRITER)));

        // Setting replaces the roles held, and setting none removes the user.
        userRoleClient.setRoles(adminToken, budi.getJid(), Set.of(PROBLEM_ADMIN));
        userRoleClient.setRoles(adminToken, andi.getJid(), Set.of());

        assertThat(getRoles(adminToken, andi.getJid(), budi.getJid())).containsExactly(
                userWithRoles(budi.getJid(), Set.of(PROBLEM_ADMIN)));

        assertNotFound(() -> userRoleClient.setRoles(adminToken, "nonexistent", ADMIN_ROLES));
    }

    @Test
    void filters_roles_by_role() {
        User eka = createUser("eka");
        User fani = createUser("fani");
        grantProblemWriter(eka);
        userRoleClient.setRoles(adminToken, fani.getJid(), Set.of(CONTEST_ADMIN));
        grantProblemWriter(fani);

        assertThat(getRoles(adminToken, ADMIN_ROLES, eka.getJid(), fani.getJid())).containsExactly(
                userWithRoles(fani.getJid(), Set.of(CONTEST_ADMIN, PROBLEM_WRITER)));
        assertThat(getRoles(adminToken, Set.of(PROBLEM_WRITER), eka.getJid(), fani.getJid())).containsExactly(
                userWithRoles(fani.getJid(), Set.of(CONTEST_ADMIN, PROBLEM_WRITER)),
                userWithRoles(eka.getJid(), Set.of(PROBLEM_WRITER)));

        User sam = createUser("sam2");
        userRoleClient.setRoles(superadminToken, sam.getJid(), Set.of(SYSTEM_ADMIN));
        assertForbidden(() -> getRoles(getToken(sam), Set.of(PROBLEM_WRITER)));
    }

    @Test
    void pages_roles_most_recently_granted_first() {
        List<String> writerJids = new ArrayList<>();
        for (int i = 0; i < 21; i++) {
            User writer = createUser("writer" + i);
            grantProblemWriter(writer);
            writerJids.add(writer.getJid());
        }

        GetRolesParams params = new GetRolesParams();
        params.role = Set.of(PROBLEM_WRITER);
        Page<UserWithRoles> page1 = userRoleClient.getRoles(adminToken, params).getData();
        params.page = 2;
        Page<UserWithRoles> page2 = userRoleClient.getRoles(adminToken, params).getData();

        assertThat(page1.getTotalCount()).isGreaterThanOrEqualTo(21);
        assertThat(Lists.transform(page1.getPage(), UserWithRoles::getUserJid))
                .isEqualTo(Lists.reverse(writerJids.subList(1, 21)));
        assertThat(page2.getPage().get(0).getUserJid()).isEqualTo(writerJids.get(0));
    }

    @Test
    void filters_roles_by_term() {
        User hana = createUser("hana");
        User hani = createUser("hani");
        User joko = createUser("joko");
        grantProblemWriter(hana);
        grantProblemWriter(hani);
        grantProblemWriter(joko);

        GetRolesParams params = new GetRolesParams();
        params.role = Set.of(PROBLEM_WRITER);
        params.term = "han";
        Page<UserWithRoles> page = userRoleClient.getRoles(adminToken, params).getData();

        assertThat(page.getTotalCount()).isEqualTo(2);
        assertThat(Lists.transform(page.getPage(), UserWithRoles::getUserJid))
                .containsExactly(hani.getJid(), hana.getJid());
        assertThat(Lists.transform(page.getPage(), UserWithRoles::getUserJid)).doesNotContain(joko.getJid());
    }

    @Test
    void refuses_superadmin_role() {
        User budi = createUser("budi2");

        assertBadRequest(() -> userRoleClient.setRoles(adminToken, budi.getJid(), Set.of(SUPERADMIN)));
        assertBadRequest(() -> userRoleClient.addRoles(adminToken, new UserRolesAddData.Builder()
                .addUsernames("budi2")
                .addRoles(SUPERADMIN)
                .build()));
    }

    @Test
    void problem_admin_manages_only_problem_writers() {
        User pia = createUser("pia");
        String piaToken = getToken(pia);
        userRoleClient.setRoles(superadminToken, pia.getJid(), Set.of(PROBLEM_ADMIN));

        User cici = createUser("cici");
        String ciciToken = getToken(cici);
        userRoleClient.setRoles(adminToken, cici.getJid(), Set.of(CONTEST_ADMIN));

        userRoleClient.addRoles(piaToken, new UserRolesAddData.Builder()
                .addUsernames("cici")
                .addRoles(PROBLEM_WRITER)
                .build());

        assertThat(getRoles(piaToken, pia.getJid(), cici.getJid())).containsExactly(
                userWithRoles(cici.getJid(), Set.of(PROBLEM_WRITER)));

        assertForbidden(() -> userRoleClient.setRoles(piaToken, cici.getJid(), Set.of(CONTEST_ADMIN)));
        assertForbidden(() -> userRoleClient.addRoles(piaToken, new UserRolesAddData.Builder()
                .addUsernames("cici")
                .addRoles(CONTEST_ADMIN)
                .build()));

        userRoleClient.setRoles(piaToken, cici.getJid(), Set.of());
        assertThat(getRoles(piaToken, cici.getJid())).isEmpty();
        assertThat(userWebClient.getWebConfig(ciciToken).getRoles()).containsExactly(CONTEST_ADMIN);
    }

    @Test
    void system_admin_hides_and_keeps_problem_writer_role() {
        User sam = createUser("sam");
        String samToken = getToken(sam);
        userRoleClient.setRoles(superadminToken, sam.getJid(), Set.of(SYSTEM_ADMIN));

        User dodi = createUser("dodi");
        String dodiToken = getToken(dodi);
        grantProblemWriter(dodi);

        assertThat(getRoles(samToken, dodi.getJid())).isEmpty();
        assertForbidden(() -> userRoleClient.addRoles(samToken, new UserRolesAddData.Builder()
                .addUsernames("dodi")
                .addRoles(PROBLEM_WRITER)
                .build()));

        userRoleClient.setRoles(samToken, dodi.getJid(), Set.of(CONTEST_ADMIN));
        assertThat(getRoles(samToken, dodi.getJid())).containsExactly(
                userWithRoles(dodi.getJid(), Set.of(CONTEST_ADMIN)));
        assertThat(userWebClient.getWebConfig(dodiToken).getRoles()).containsExactlyInAnyOrder(
                CONTEST_ADMIN, PROBLEM_WRITER);

        userRoleClient.setRoles(samToken, dodi.getJid(), Set.of());
        assertThat(userWebClient.getWebConfig(dodiToken).getRoles()).containsExactly(PROBLEM_WRITER);
    }

    @Test
    void protects_superadmin_and_own_system_admin_role() {
        String superadminJid = getSuperadminJid();

        assertForbidden(() -> userRoleClient.setRoles(adminToken, superadminJid, ADMIN_ROLES));
        assertForbidden(() -> userRoleClient.setRoles(superadminToken, superadminJid, Set.of()));
        assertThat(userRoleClient.addRoles(adminToken, new UserRolesAddData.Builder()
                .addUsernames("superadmin")
                .addRoles(CONTEST_ADMIN, PROBLEM_WRITER)
                .build()).getAddedUserProfilesMap()).containsOnlyKeys("superadmin");
        assertThat(getRoles(adminToken, Set.of(CONTEST_ADMIN, PROBLEM_WRITER), superadminJid)).isEmpty();

        assertForbidden(() -> userRoleClient.setRoles(adminToken, admin.getJid(), Set.of(PROBLEM_ADMIN)));
        assertForbidden(() -> userRoleClient.setRoles(adminToken, admin.getJid(), Set.of()));
    }

    private List<UserWithRoles> getRoles(String token, String... userJids) {
        return getRoles(token, Set.of(), userJids);
    }

    private List<UserWithRoles> getRoles(String token, Set<UserRole> roles, String... userJids) {
        GetRolesParams params = new GetRolesParams();
        params.role = roles;

        Set<String> jids = Set.of(userJids);
        return userRoleClient.getRoles(token, params).getData().getPage()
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
}

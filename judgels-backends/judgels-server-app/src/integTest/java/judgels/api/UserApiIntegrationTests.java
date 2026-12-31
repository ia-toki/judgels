package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import judgels.BaseJudgelsApiIntegrationTests;
import judgels.api.session.Credentials;
import judgels.api.session.Session;
import judgels.api.user.User;
import judgels.api.user.UserData;
import judgels.api.user.UserUpdateData;
import judgels.api.user.info.UserInfo;
import judgels.client.SessionClient;
import judgels.client.UserClient;
import judgels.client.UserClient.GetUsersParams;
import judgels.client.UserInfoClient;
import org.junit.jupiter.api.Test;

class UserApiIntegrationTests extends BaseJudgelsApiIntegrationTests {
    private static final String OWNER = "owner";

    private final UserClient userClient = createClient(UserClient.class);
    private final UserInfoClient infoClient = createClient(UserInfoClient.class);
    private final SessionClient sessionClient = createClient(SessionClient.class);

    @Test
    void create_get_export_users() {
        User fani = userClient.createUser(adminToken, new UserData.Builder()
                .username("fani")
                .password("pass")
                .email("fani@domain.com")
                .build());

        assertThat(fani.getUsername()).isEqualTo("fani");
        assertThat(fani.getEmail()).isEqualTo("fani@domain.com");

        assertThat(userClient.getUser(adminToken, fani.getJid())).isEqualTo(fani);

        User eka = userClient.createUser(adminToken, new UserData.Builder()
                .username("eka")
                .password("pass")
                .email("eka@domain.com")
                .build());

        sessionClient.logIn(Credentials.of("fani", "pass")).getToken();

        var response = userClient.getUsers(adminToken, null);
        assertThat(response.getData().getPage()).contains(eka, fani);
        assertThat(response.getLastSessionTimesMap()).containsKeys(fani.getJid());
        assertThat(response.getLastSessionTimesMap()).doesNotContainKeys(eka.getJid());

        String exportedCsv = userClient.exportUsers(adminToken, List.of("eka", "fani"));
        assertThat(exportedCsv).isEqualTo(String.format("username,jid,email\n"
                + "eka,%s,eka@domain.com\n"
                + "fani,%s,fani@domain.com\n", eka.getJid(), fani.getJid()));

        exportedCsv = userClient.exportUsers(List.of("eka", "fani"));
        assertThat(exportedCsv).isEqualTo(String.format("username,jid\n"
                + "eka,%s\n"
                + "fani,%s\n", eka.getJid(), fani.getJid()));
    }

    @Test
    void get_users__with_term_filter() {
        User hana = createUser("hana");
        User johan = createUser("johan");
        createUser("joko");

        var params = new GetUsersParams();
        params.term = "han";
        var users = userClient.getUsers(adminToken, params).getData();

        assertThat(users.getTotalCount()).isEqualTo(2);
        assertThat(users.getPage()).extracting(User::getJid).containsExactly(hana.getJid(), johan.getJid());
    }

    @Test
    void update_user() {
        User indra = createUser("indra");
        Session session = sessionClient.logIn(Credentials.of("indra", "pass"));

        User updated = userClient.updateUser(adminToken, indra.getJid(), new UserUpdateData.Builder()
                .username("indra2")
                .build());
        assertThat(updated).isEqualTo(new User.Builder().from(indra).username("indra2").build());
        assertThat(userClient.getUser(adminToken, indra.getJid())).isEqualTo(updated);

        updated = userClient.updateUser(adminToken, indra.getJid(), new UserUpdateData.Builder()
                .email("indra2@domain.com")
                .build());
        assertThat(updated).isEqualTo(
                new User.Builder().from(indra).username("indra2").email("indra2@domain.com").build());
        assertThat(userClient.getUser(adminToken, indra.getJid())).isEqualTo(updated);

        // Users stay logged in unless their password changes.
        assertPermitted(() -> userClient.getMyself(session.getToken()));

        assertThat(userClient.updateUser(adminToken, indra.getJid(), new UserUpdateData.Builder()
                .password("newpass")
                .build())).isEqualTo(updated);
        assertUnauthorized(() -> userClient.getMyself(session.getToken()));
        assertForbidden(() -> sessionClient.logIn(Credentials.of("indra2", "pass")));
        assertPermitted(() -> sessionClient.logIn(Credentials.of("indra2", "newpass")));

        // Sending the current username and email is not a conflict.
        assertThat(userClient.updateUser(adminToken, indra.getJid(), new UserUpdateData.Builder()
                .username("indra2")
                .email("indra2@domain.com")
                .build())).isEqualTo(updated);
    }

    @Test
    void import_users() {
        var response = userClient.importUsers(adminToken, "country,name,email,username,password\n"
                + "ID,Andi Indo,andi@judgels.com,andi,123\r\n"
                + "TH,Budi Thai,budi@judgels.com,budi,456\n");
        assertThat(response.getCreatedUsernames()).containsExactly("andi", "budi");
        assertThat(response.getUpdatedUsernames()).isEmpty();

        response = userClient.importUsers(adminToken, "country,name,email,username,password\r\n"
                + "TH,Budi Thai 2,budi2@judgels.com,budi,333\n"
                + "MY,Caca Malay,caca@judgels.com,caca,777\n");
        assertThat(response.getCreatedUsernames()).containsExactly("caca");
        assertThat(response.getUpdatedUsernames()).containsExactly("budi");

        response = userClient.importUsers(adminToken, "username,password\r\n"
                + "caca,778\n");
        assertThat(response.getUpdatedUsernames()).containsExactly("caca");

        response = userClient.importUsers(adminToken, "jid,email,username,password\r\n"
                + "JID123,dudi@judgels.com,dudi,888\n");
        assertThat(response.getCreatedUsernames()).containsExactly("dudi");

        response = userClient.importUsers(adminToken, "jid,email,username,password\r\n"
                + ",sari@judgels.com,sari,999\n"
                + " ,tono@judgels.com,tono,999\n"
                + ",caca@judgels.com,caca,778\n");
        assertThat(response.getCreatedUsernames()).containsExactly("sari", "tono");
        assertThat(response.getUpdatedUsernames()).containsExactly("caca");

        response = userClient.importUsers(adminToken, "username,email\r\n"
                + "dudi,dudidudi@judgels.com\n");
        assertThat(response.getUpdatedUsernames()).containsExactly("dudi");

        User andi = userClient.getUserByUsername(adminToken, "andi");
        assertThat(andi.getEmail()).isEqualTo("andi@judgels.com");
        UserInfo andiInfo = infoClient.getInfo(adminToken, andi.getJid());
        assertThat(andiInfo.getCountry()).contains("ID");
        assertThat(andiInfo.getName()).contains("Andi Indo");
        Session andiSession = sessionClient.logIn(Credentials.of("andi", "123"));

        User budi = userClient.getUserByUsername(adminToken, "budi");
        assertThat(budi.getEmail()).isEqualTo("budi2@judgels.com");
        UserInfo budiInfo = infoClient.getInfo(adminToken, budi.getJid());
        assertThat(budiInfo.getCountry()).contains("TH");
        assertThat(budiInfo.getName()).contains("Budi Thai 2");
        Session budiSession = sessionClient.logIn(Credentials.of("budi", "333"));

        User caca = userClient.getUserByUsername(adminToken, "caca");
        assertThat(caca.getEmail()).isEqualTo("caca@judgels.com");
        UserInfo cacaInfo = infoClient.getInfo(adminToken, caca.getJid());
        assertThat(cacaInfo.getCountry()).contains("MY");
        assertThat(cacaInfo.getName()).contains("Caca Malay");
        Session cacaSession = sessionClient.logIn(Credentials.of("caca", "778"));

        User dudi = userClient.getUserByUsername(adminToken, "dudi");
        assertThat(dudi.getJid()).isEqualTo("JID123");
        assertThat(dudi.getEmail()).isEqualTo("dudidudi@judgels.com");
        Session dudiSession = sessionClient.logIn(Credentials.of("dudi", "888"));

        User sari = userClient.getUserByUsername(adminToken, "sari");
        User tono = userClient.getUserByUsername(adminToken, "tono");
        assertThat(sari.getJid()).startsWith("JIDUSER");
        assertThat(tono.getJid()).startsWith("JIDUSER").isNotEqualTo(sari.getJid());

        // Users stay logged in unless their password changes.
        response = userClient.importUsers(adminToken, "username,country\r\n"
                + "andi,SG\n"
                + "budi,SG\n"
                + "caca,SG\n"
                + "dudi,SG\n");
        assertThat(response.getUpdatedUsernames()).containsExactly("andi", "budi", "caca", "dudi");

        assertPermitted(() -> userClient.getUser(andiSession.getToken(), andi.getJid()));
        assertPermitted(() -> userClient.getUser(budiSession.getToken(), budi.getJid()));
        assertPermitted(() -> userClient.getUser(cacaSession.getToken(), caca.getJid()));
        assertPermitted(() -> userClient.getUser(dudiSession.getToken(), dudi.getJid()));

        response = userClient.importUsers(adminToken, "username,password\r\n"
                + "andi,111\n"
                + "budi,222\n"
                + "caca,333\n"
                + "dudi,444\n");
        assertThat(response.getUpdatedUsernames()).containsExactly("andi", "budi", "caca", "dudi");

        assertUnauthorized(() -> userClient.getUser(andiSession.getToken(), andi.getJid()));
        assertUnauthorized(() -> userClient.getUser(budiSession.getToken(), budi.getJid()));
        assertUnauthorized(() -> userClient.getUser(cacaSession.getToken(), caca.getJid()));
        assertUnauthorized(() -> userClient.getUser(dudiSession.getToken(), dudi.getJid()));
    }

    @Test
    void get_myself() {
        assertThat(userClient.getMyself(adminToken).getUsername()).isEqualTo("admin");
    }

    @Test
    void create_user__bad_request() {
        createUser("gita");

        assertBadRequest(() -> userClient.createUser(adminToken, new UserData.Builder()
                .username("gita")
                .password("pass")
                .email("other@domain2.com")
                .build()))
                .hasMessageContaining("Username 'gita' already exists.");

        assertBadRequest(() -> userClient.createUser(adminToken, new UserData.Builder()
                .username("hani")
                .password("pass")
                .email("gita@domain.com")
                .build()))
                .hasMessageContaining("Email 'gita@domain.com' already exists.");

        assertBadRequest(() -> userClient.createUser(adminToken, new UserData.Builder()
                .username("bad user!")
                .password("pass")
                .email("bad@domain.com")
                .build()))
                .hasMessageContaining("Invalid username: 'bad user!'");

        assertBadRequest(() -> userClient.createUser(adminToken, new UserData.Builder()
                .username("hani")
                .password("pass")
                .email("")
                .build()))
                .hasMessageContaining("Invalid email: ''");

        assertBadRequest(() -> userClient.createUser(adminToken, new UserData.Builder()
                .username("hani")
                .password("")
                .email("hani@domain.com")
                .build()))
                .hasMessageContaining("The password cannot be empty.");

        assertNotFound(() -> userClient.getUserByUsername(adminToken, "hani"))
                .hasMessageContaining("User 'hani' not found.");
    }

    @Test
    void update_user__bad_request() {
        createUser("kiki");
        User lala = createUser("lala");

        assertBadRequest(() -> userClient.updateUser(adminToken, lala.getJid(), new UserUpdateData.Builder()
                .username("kiki")
                .build()))
                .hasMessageContaining("Username 'kiki' already exists.");
        assertBadRequest(() -> userClient.updateUser(adminToken, lala.getJid(), new UserUpdateData.Builder()
                .email("kiki@domain.com")
                .build()))
                .hasMessageContaining("Email 'kiki@domain.com' already exists.");
        assertBadRequest(() -> userClient.updateUser(adminToken, lala.getJid(), new UserUpdateData.Builder()
                .username("bad user!")
                .build()))
                .hasMessageContaining("Invalid username: 'bad user!'");
        assertBadRequest(() -> userClient.updateUser(adminToken, lala.getJid(), new UserUpdateData.Builder()
                .password("")
                .build()))
                .hasMessageContaining("The password cannot be empty.");

        assertThat(userClient.getUser(adminToken, lala.getJid())).isEqualTo(lala);
        assertPermitted(() -> sessionClient.logIn(Credentials.of("lala", "pass")));
    }

    @Test
    void get_update_export_users__not_found() {
        assertNotFound(() -> userClient.exportUsers(adminToken, List.of(USER, "bogus")))
                .hasMessageContaining("User 'bogus' not found.");
        assertNotFound(() -> userClient.getUser(adminToken, "bogus")).hasMessageContaining("User 'bogus' not found.");
        assertNotFound(() -> userClient.updateUser(adminToken, "bogus", new UserUpdateData.Builder().build()))
                .hasMessageContaining("User 'bogus' not found.");
    }

    @Test
    void get_users__bad_request() {
        var params = new GetUsersParams();
        params.orderBy = "bogus";
        assertBadRequest(() -> userClient.getUsers(adminToken, params))
                .hasMessageContaining("Unknown orderBy: 'bogus'");
    }

    @Test
    void import_users__bad_request() {
        createUser("mimi");
        User nana = createUser("nana");

        assertBadRequest(() -> userClient.importUsers(adminToken, "username,password,email\n"
                + "oki,123,oki@domain.com\n"
                + "putu,123\n"))
                .hasMessageContaining("Row 3: expected 3 columns but found 2.");
        // Nothing is imported when a row is bad.
        assertNotFound(() -> userClient.getUserByUsername(adminToken, "oki"))
                .hasMessageContaining("User 'oki' not found.");

        assertBadRequest(() -> userClient.importUsers(adminToken, "username,password,email\n"
                + "oki,123,mimi@domain.com\n"))
                .hasMessageContaining("Row 2: Email 'mimi@domain.com' already exists.");
        assertBadRequest(() -> userClient.importUsers(adminToken, "username,password,email\n"
                + "oki,123,same@domain.com\n"
                + "putu,123,same@domain.com\n"))
                .hasMessageContaining("Row 3: Email 'same@domain.com' already exists.");
        assertBadRequest(() -> userClient.importUsers(adminToken, "username,email\n"
                + "nana,mimi@domain.com\n"))
                .hasMessageContaining("Row 2: Email 'mimi@domain.com' already exists.");

        assertBadRequest(() -> userClient.importUsers(adminToken, "jid,username\n"
                + nana.getJid() + ",mimi\n"))
                .hasMessageContaining("Row 2: Username 'mimi' already exists.");

        assertBadRequest(() -> userClient.importUsers(adminToken, "jid,email\n"
                + nana.getJid() + ",nana2@domain.com\n"
                + ",oki@domain.com\n"))
                .hasMessageContaining("Row 3: either 'jid' or 'username' must be filled in.");
        assertBadRequest(() -> userClient.importUsers(adminToken, "jid,username,password,email\n"
                + ",,123,oki@domain.com\n"))
                .hasMessageContaining("Row 2: either 'jid' or 'username' must be filled in.");
        assertThat(userClient.getUserByUsername(adminToken, "nana").getEmail()).isEqualTo("nana@domain.com");

        assertBadRequest(() -> userClient.importUsers(adminToken, "username,password,email\n"
                + "bad user!,123,bad@domain.com\n"))
                .hasMessageContaining("Row 2: Invalid username: 'bad user!'");

        assertBadRequest(() -> userClient.importUsers(adminToken, "username,password,email\n"
                + "oki,,oki@domain.com\n"))
                .hasMessageContaining("Row 2: The password cannot be empty.");
        assertBadRequest(() -> userClient.importUsers(adminToken, "username,password\n"
                + "mimi,newpass\n"
                + "nana,\n"))
                .hasMessageContaining("Row 3: The password cannot be empty.");
        assertPermitted(() -> sessionClient.logIn(Credentials.of("mimi", "pass")));
        assertPermitted(() -> sessionClient.logIn(Credentials.of("nana", "pass")));
    }

    @Test
    void create_update_get_import_users__access() {
        assertAccess(
                token -> userClient.createUser(token, new UserData.Builder()
                        .username(randomString())
                        .password(randomString())
                        .email(randomString() + "@domain.com")
                        .build()),
                token -> userClient.updateUser(token, user.getJid(), new UserUpdateData.Builder().build()),
                token -> userClient.getUsers(token, null),
                token -> userClient.getUserByUsername(token, USER),
                token -> userClient.importUsers(token, "country,name,email,username,password\n"))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);
    }

    @Test
    void get_user__access() {
        User owner = createUser(OWNER);
        getToken(owner);

        assertAccess(token -> userClient.getUser(token, owner.getJid()))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN, OWNER);
    }

    @Test
    void export_users__access() {
        assertAccess(token -> userClient.exportUsers(token, List.of(USER)))
                .permitted(ADMIN, USER, GUEST);
    }
}

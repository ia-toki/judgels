package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import judgels.BaseJudgelsApiIntegrationTests;
import judgels.api.session.Credentials;
import judgels.api.session.Session;
import judgels.api.user.User;
import judgels.api.user.UserData;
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

        assertNotFound(() -> userClient.getUser(adminToken, "bogus"));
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

        String exportedCsv = userClient.exportUsers(adminToken, List.of("eka", "fani", "bogus"));
        assertThat(exportedCsv).isEqualTo(String.format("username,jid,email\n"
                + "eka,%s,eka@domain.com\n"
                + "fani,%s,fani@domain.com\n", eka.getJid(), fani.getJid()));

        exportedCsv = userClient.exportUsers(List.of("eka", "fani", "bogus"));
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
    void create_user__bad_request() {
        userClient.createUser(adminToken, new UserData.Builder()
                .username("gita")
                .password("pass")
                .email("gita@domain.com")
                .build());

        assertThatThrownBy(() -> userClient.createUser(adminToken, new UserData.Builder()
                .username("gita")
                .password("pass")
                .email("other@domain2.com")
                .build()))
                .hasFieldOrPropertyWithValue("code", 500); // TODO(fushar): should be 400

        assertThatThrownBy(() -> userClient.createUser(adminToken, new UserData.Builder()
                .username("hani")
                .password("pass")
                .email("gita@domain.com")
                .build()))
                .hasFieldOrPropertyWithValue("code", 500); // TODO(fushar): should be 400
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
    void access() {
        User owner = createUser(OWNER);
        getToken(owner);

        assertAccess(
                token -> userClient.createUser(token, new UserData.Builder()
                        .username(randomString())
                        .password(randomString())
                        .email(randomString() + "@domain.com")
                        .build()),
                token -> userClient.getUsers(token, null),
                token -> userClient.getUserByUsername(token, USER),
                token -> userClient.importUsers(token, "country,name,email,username,password\n"))
                .forbidden(USER)
                .permitted(ADMIN);
        assertAccess(token -> userClient.getUser(token, owner.getJid()))
                .forbidden(USER)
                .permitted(ADMIN, OWNER);
        assertAccess(token -> userClient.exportUsers(token, List.of(USER)))
                .permitted(ADMIN, USER, GUEST);
    }
}

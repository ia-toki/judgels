package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;

import judgels.BaseJudgelsApiIntegrationTests;
import judgels.api.session.Credentials;
import judgels.api.session.Session;
import judgels.api.user.User;
import judgels.client.SessionClient;
import judgels.client.UserClient;
import org.junit.jupiter.api.Test;

class SessionApiIntegrationTests extends BaseJudgelsApiIntegrationTests {
    private final SessionClient sessionClient = createClient(SessionClient.class);
    private final UserClient userClient = createClient(UserClient.class);

    @Test
    void log_in_log_out() {
        Credentials credentials = Credentials.of("andi", "pass");
        assertForbidden(() -> sessionClient.logIn(credentials));

        User user = createUser("andi");

        assertForbidden(() -> sessionClient.logIn(Credentials.of("andi", "wrong")));

        Session session = sessionClient.logIn(credentials);
        assertThat(session.getUserJid()).isEqualTo(user.getJid());

        String token = session.getToken();
        assertThat(token).isNotEmpty();

        assertPermitted(() -> userClient.getUser(token, user.getJid()));

        String anotherToken = sessionClient.logIn(credentials).getToken();

        assertThat(token).isNotEqualTo(anotherToken);

        sessionClient.logOut(session.getToken());

        assertUnauthorized(() -> userClient.getUser(token, user.getJid()));

        assertPermitted(() -> sessionClient.logIn(Credentials.of(user.getEmail(), "pass")));
    }
}

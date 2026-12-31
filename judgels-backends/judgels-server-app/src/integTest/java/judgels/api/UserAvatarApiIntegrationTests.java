package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import judgels.BaseJudgelsApiIntegrationTests;
import judgels.api.user.User;
import judgels.client.UserAvatarClient;
import org.junit.jupiter.api.Test;

class UserAvatarApiIntegrationTests extends BaseJudgelsApiIntegrationTests {
    private static final String OWNER = "owner";

    private final UserAvatarClient avatarClient = createClient(UserAvatarClient.class);

    @Test
    void update_render_delete_avatar() throws Exception {
        User andi = createUser("andi");
        String andiToken = getToken(andi);

        String avatarUrl = "http://localhost:9090/api/v2/users/" + andi.getJid() + "/avatar";

        assertThat(avatarClient.hasAvatar(andi.getJid())).isFalse();
        HttpResponse<String> defaultAvatar = fetch(avatarUrl);
        assertThat(defaultAvatar.statusCode()).isEqualTo(200);

        avatarClient.updateAvatar(andiToken, andi.getJid(),
                file("avatar.png", "AVATAR"));
        assertThat(avatarClient.hasAvatar(andi.getJid())).isTrue();
        assertThat(fetch(avatarUrl).body()).isEqualTo("AVATAR");

        avatarClient.deleteAvatar(andiToken, andi.getJid());
        assertThat(avatarClient.hasAvatar(andi.getJid())).isFalse();
        assertThat(fetch(avatarUrl).body()).isEqualTo(defaultAvatar.body());
    }

    @Test
    void delete_avatar__not_found() {
        assertNotFound(() -> avatarClient.deleteAvatar(superadminToken, "bogus"))
                .hasMessageContaining("User 'bogus' not found.");
    }

    @Test
    void update_delete_avatar__access() {
        User owner = createUser(OWNER);
        getToken(owner);

        assertAccess(
                token -> avatarClient.updateAvatar(token, owner.getJid(), file("avatar.png", "AVATAR")),
                token -> avatarClient.deleteAvatar(token, owner.getJid()))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN, OWNER);
    }
}

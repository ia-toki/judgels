package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;

import judgels.BaseJudgelsApiIntegrationTests;
import judgels.api.user.User;
import judgels.api.user.info.UserInfo;
import judgels.client.UserInfoClient;
import org.junit.jupiter.api.Test;

class UserInfoApiIntegrationTests extends BaseJudgelsApiIntegrationTests {
    private static final String OWNER = "owner";

    private final UserInfoClient infoClient = createClient(UserInfoClient.class);

    @Test
    void update_get_info() {
        User andi = createUser("andi");

        UserInfo info = new UserInfo.Builder().build();
        infoClient.updateInfo(adminToken, andi.getJid(), info);
        assertThat(infoClient.getInfo(adminToken, andi.getJid())).isEqualTo(info);

        info = new UserInfo.Builder()
                .name("Andi")
                .gender("MALE")
                .country("id")
                .homeAddress("address")
                .shirtSize("L")
                .institutionName("university")
                .institutionCountry("nation")
                .institutionProvince("province")
                .institutionCity("town")
                .build();
        infoClient.updateInfo(adminToken, andi.getJid(), info);
        assertThat(infoClient.getInfo(adminToken, andi.getJid())).isEqualTo(info);

        UserInfo updatedInfo = infoClient.updateInfo(adminToken, andi.getJid(), new UserInfo.Builder()
                .name("Andi Smith")
                .build());
        assertThat(updatedInfo).isEqualTo(new UserInfo.Builder().from(info).name("Andi Smith").build());
        assertThat(infoClient.getInfo(adminToken, andi.getJid())).isEqualTo(updatedInfo);

        assertBadRequest(() -> infoClient.updateInfo(adminToken, andi.getJid(), new UserInfo.Builder()
                .name("a".repeat(256))
                .build()))
                .hasMessageContaining("Field 'name' cannot contain more than 255 characters.");
        assertThat(infoClient.getInfo(adminToken, andi.getJid())).isEqualTo(updatedInfo);

        updatedInfo = infoClient.updateInfo(adminToken, andi.getJid(), new UserInfo.Builder()
                .name("")
                .gender("")
                .country("")
                .homeAddress("")
                .shirtSize("")
                .institutionName("")
                .institutionCountry("")
                .institutionProvince("")
                .institutionCity("")
                .build());
        assertThat(updatedInfo).isEqualTo(new UserInfo.Builder().build());
        assertThat(infoClient.getInfo(adminToken, andi.getJid())).isEqualTo(updatedInfo);
    }

    @Test
    void update_info__null() throws Exception {
        User budi = createUser("budi");
        UserInfo info = new UserInfo.Builder().name("Budi").country("ID").build();
        infoClient.updateInfo(adminToken, budi.getJid(), info);

        String path = "/api/v2/users/" + budi.getJid() + "/info";
        assertNullRejected(adminToken, path, "{\"name\": \"Budi Smith\", \"country\": null}", "country");
        assertThat(infoClient.getInfo(adminToken, budi.getJid())).isEqualTo(info);
    }

    @Test
    void access() {
        User owner = createUser(OWNER);
        getToken(owner);

        assertAccess(
                token -> infoClient.getInfo(token, owner.getJid()),
                token -> infoClient.updateInfo(token, owner.getJid(), new UserInfo.Builder().build()))
                .forbidden(USER)
                .permitted(ADMIN, OWNER);
    }
}

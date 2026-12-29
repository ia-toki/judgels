package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;

import judgels.BaseJudgelsApiIntegrationTests;
import judgels.api.setting.AppSettings;
import judgels.api.setting.AppSettingsUpdateData;
import judgels.api.setting.HomeSettings;
import judgels.api.setting.HomeSettingsUpdateData;
import judgels.api.setting.SettingUpdateData;
import judgels.api.setting.TrainingAccountPasswordResetSettingsUpdateData;
import judgels.api.setting.TrainingAccountRegistrationSettingsUpdateData;
import judgels.api.setting.TrainingGoogleAnalyticsSettingsUpdateData;
import judgels.api.user.role.UserRole;
import judgels.api.user.web.UserWebConfig;
import judgels.client.SettingClient;
import judgels.client.UserWebClient;
import org.junit.jupiter.api.Test;

class UserWebApiIntegrationTests extends BaseJudgelsApiIntegrationTests {
    private final UserWebClient webClient = createClient(UserWebClient.class);
    private final SettingClient settingClient = createClient(SettingClient.class);

    @Test
    void get_web_config() {
        UserWebConfig anonymousConfig = webClient.getWebConfig();
        assertThat(anonymousConfig.getAppName()).isEqualTo(AppSettings.DEFAULT_NAME);
        assertThat(anonymousConfig.getAppSlogan()).isEqualTo(AppSettings.DEFAULT_SLOGAN);
        assertThat(anonymousConfig.getAppFooter()).isEmpty();
        assertThat(anonymousConfig.getHomeBanner()).isEqualTo(HomeSettings.DEFAULT_BANNER);
        assertThat(anonymousConfig.getRoles()).isEmpty();
        assertThat(anonymousConfig.getProfile()).isEmpty();
        assertThat(anonymousConfig.getTrainingAccountRegistrationEnabled()).isFalse();
        assertThat(anonymousConfig.getTrainingAccountPasswordResetEnabled()).isFalse();
        assertThat(anonymousConfig.getTrainingEnabled()).isTrue();
        assertThat(anonymousConfig.getRatingEnabled()).isTrue();
        assertThat(anonymousConfig.getGoogleAuthClientId()).isEmpty();
        assertThat(anonymousConfig.getRecaptchaSiteKey()).isEmpty();
        assertThat(anonymousConfig.getTrainingGoogleAnalyticsTrackingId()).isEmpty();

        UserWebConfig adminConfig = webClient.getWebConfig(adminToken);
        assertThat(adminConfig.getRoles()).containsExactlyInAnyOrder(
                UserRole.SYSTEM_ADMIN,
                UserRole.PROBLEM_ADMIN,
                UserRole.CONTEST_ADMIN,
                UserRole.TRAINING_ADMIN);
        assertThat(adminConfig.getProfile()).isPresent();
        assertThat(adminConfig.getProfile().get().getUsername()).isEqualTo("admin");

        UserWebConfig superadminConfig = webClient.getWebConfig(superadminToken);
        assertThat(superadminConfig.getRoles()).containsExactlyInAnyOrder(UserRole.values());

        settingClient.updateSettings(adminToken, new SettingUpdateData.Builder()
                .app(new AppSettingsUpdateData.Builder()
                        .name("Updated")
                        .slogan("Updated slogan")
                        .announcement("Hi")
                        .footer("<a href=\"https://example.com/privacy\">Privacy Policy</a>")
                        .build())
                .home(new HomeSettingsUpdateData.Builder()
                        .banner("<h1>Updated</h1>")
                        .build())
                .trainingAccountRegistration(new TrainingAccountRegistrationSettingsUpdateData.Builder()
                        .enabled(true)
                        .build())
                .trainingAccountPasswordReset(new TrainingAccountPasswordResetSettingsUpdateData.Builder()
                        .enabled(true)
                        .build())
                .trainingGoogleAnalytics(new TrainingGoogleAnalyticsSettingsUpdateData.Builder()
                        .trackingId("G-TEST")
                        .build())
                .build());

        UserWebConfig updatedConfig = webClient.getWebConfig();
        assertThat(updatedConfig.getAppName()).isEqualTo("Updated");
        assertThat(updatedConfig.getAppSlogan()).isEqualTo("Updated slogan");
        assertThat(updatedConfig.getAppAnnouncement()).contains("Hi");
        assertThat(updatedConfig.getAppFooter()).contains("<a href=\"https://example.com/privacy\">Privacy Policy</a>");
        assertThat(updatedConfig.getHomeBanner()).isEqualTo("<h1>Updated</h1>");
        assertThat(updatedConfig.getTrainingAccountRegistrationEnabled()).isTrue();
        assertThat(updatedConfig.getTrainingAccountPasswordResetEnabled()).isTrue();
        assertThat(updatedConfig.getTrainingGoogleAnalyticsTrackingId()).contains("G-TEST");
    }
}

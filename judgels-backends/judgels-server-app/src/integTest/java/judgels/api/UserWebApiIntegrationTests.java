package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;

import judgels.BaseJudgelsApiIntegrationTests;
import judgels.api.setting.AppSettings;
import judgels.api.setting.HomeSettings;
import judgels.api.setting.SettingUpdateData;
import judgels.api.setting.TrainingAccountPasswordResetSettings;
import judgels.api.setting.TrainingAccountRegistrationSettings;
import judgels.api.setting.TrainingGoogleAnalyticsSettings;
import judgels.api.user.role.UserRole;
import judgels.api.user.web.UserWebConfig;
import judgels.client.SettingClient;
import judgels.client.UserWebClient;
import org.junit.jupiter.api.Test;

class UserWebApiIntegrationTests extends BaseJudgelsApiIntegrationTests {
    private final UserWebClient userWebClient = createClient(UserWebClient.class);
    private final SettingClient settingClient = createClient(SettingClient.class);

    @Test
    void get_web_config() {
        UserWebConfig anonymousConfig = userWebClient.getWebConfig();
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

        UserWebConfig adminConfig = userWebClient.getWebConfig(adminToken);
        assertThat(adminConfig.getRoles()).containsExactlyInAnyOrder(
                UserRole.SYSTEM_ADMIN,
                UserRole.PROBLEM_ADMIN,
                UserRole.CONTEST_ADMIN,
                UserRole.TRAINING_ADMIN);
        assertThat(adminConfig.getProfile()).isPresent();
        assertThat(adminConfig.getProfile().get().getUsername()).isEqualTo("admin");

        UserWebConfig superadminConfig = userWebClient.getWebConfig(superadminToken);
        assertThat(superadminConfig.getRoles()).containsExactlyInAnyOrder(UserRole.values());

        settingClient.updateSettings(adminToken, new SettingUpdateData.Builder()
                .app(new AppSettings.Builder()
                        .name("Updated")
                        .slogan("Updated slogan")
                        .announcement("Hi")
                        .footer("<a href=\"https://example.com/privacy\">Privacy Policy</a>")
                        .build())
                .home(new HomeSettings.Builder()
                        .banner("<h1>Updated</h1>")
                        .build())
                .trainingAccountRegistration(new TrainingAccountRegistrationSettings.Builder()
                        .enabled(true)
                        .recaptchaEnabled(false)
                        .activationEmailTemplate(TrainingAccountRegistrationSettings.DEFAULT_ACTIVATION_EMAIL_TEMPLATE)
                        .build())
                .trainingAccountPasswordReset(new TrainingAccountPasswordResetSettings.Builder()
                        .enabled(true)
                        .requestEmailTemplate(TrainingAccountPasswordResetSettings.DEFAULT_REQUEST_EMAIL_TEMPLATE)
                        .resetEmailTemplate(TrainingAccountPasswordResetSettings.DEFAULT_RESET_EMAIL_TEMPLATE)
                        .build())
                .trainingGoogleAnalytics(new TrainingGoogleAnalyticsSettings.Builder()
                        .trackingId("G-TEST")
                        .build())
                .build());

        UserWebConfig updatedConfig = userWebClient.getWebConfig();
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

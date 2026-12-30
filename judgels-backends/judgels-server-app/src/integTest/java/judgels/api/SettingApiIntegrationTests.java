package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import judgels.BaseJudgelsApiIntegrationTests;
import judgels.api.setting.AppSettings;
import judgels.api.setting.AppSettingsUpdateData;
import judgels.api.setting.EmailTemplate;
import judgels.api.setting.EmailTemplateUpdateData;
import judgels.api.setting.HomeSettings;
import judgels.api.setting.HomeSettingsUpdateData;
import judgels.api.setting.SessionSettings;
import judgels.api.setting.SessionSettingsUpdateData;
import judgels.api.setting.SettingUpdateData;
import judgels.api.setting.Settings;
import judgels.api.setting.TrainingAccountPasswordResetSettings;
import judgels.api.setting.TrainingAccountPasswordResetSettingsUpdateData;
import judgels.api.setting.TrainingAccountRegistrationSettings;
import judgels.api.setting.TrainingAccountRegistrationSettingsUpdateData;
import judgels.api.setting.TrainingGoogleAnalyticsSettingsUpdateData;
import judgels.client.SettingClient;
import org.junit.jupiter.api.Test;

class SettingApiIntegrationTests extends BaseJudgelsApiIntegrationTests {
    private final SettingClient settingClient = createClient(SettingClient.class);

    @Test
    void update_get_settings() {
        Settings settings = settingClient.getSettings(adminToken);
        assertThat(settings.getApp().getName()).isEqualTo(AppSettings.DEFAULT_NAME);
        assertThat(settings.getApp().getSlogan()).isEqualTo(AppSettings.DEFAULT_SLOGAN);
        assertThat(settings.getApp().getAnnouncement()).isEmpty();
        assertThat(settings.getApp().getFooter()).isEmpty();
        assertThat(settings.getMailerConfigured()).isTrue();
        assertThat(settings.getRecaptchaConfigured()).isFalse();
        assertThat(settings.getHome().getBanner()).isEqualTo(HomeSettings.DEFAULT_BANNER);

        Settings updated = settingClient.updateSettings(adminToken, new SettingUpdateData.Builder()
                .app(new AppSettingsUpdateData.Builder()
                        .name("My Judge")
                        .slogan("Train hard")
                        .announcement("Maintenance tonight")
                        .footer("<a href=\"https://example.com/privacy\">Privacy Policy</a>")
                        .build())
                .home(new HomeSettingsUpdateData.Builder()
                        .banner("<h1>Hello</h1>")
                        .build())
                .build());

        assertThat(updated.getApp().getName()).isEqualTo("My Judge");
        assertThat(updated.getApp().getSlogan()).isEqualTo("Train hard");
        assertThat(updated.getApp().getAnnouncement()).contains("Maintenance tonight");
        assertThat(updated.getApp().getFooter()).contains("<a href=\"https://example.com/privacy\">Privacy Policy</a>");
        assertThat(updated.getHome().getBanner()).isEqualTo("<h1>Hello</h1>");

        assertThat(settingClient.getSettings(adminToken)).isEqualTo(updated);

        Settings partiallyUpdated = settingClient.updateSettings(adminToken, new SettingUpdateData.Builder()
                .app(new AppSettingsUpdateData.Builder()
                        .name("Our Judge")
                        .announcement("")
                        .build())
                .build());

        assertThat(partiallyUpdated).isEqualTo(new Settings.Builder()
                .from(updated)
                .app(new AppSettings.Builder()
                        .from(updated.getApp())
                        .name("Our Judge")
                        .announcement(Optional.empty())
                        .build())
                .build());
        assertThat(settingClient.getSettings(adminToken)).isEqualTo(partiallyUpdated);
    }

    @Test
    void update_get_account_settings() {
        Settings settings = settingClient.getSettings(adminToken);
        assertThat(settings.getTrainingAccountRegistration())
                .isEqualTo(new TrainingAccountRegistrationSettings.Builder()
                        .enabled(false)
                        .recaptchaEnabled(false)
                        .activationEmailTemplate(TrainingAccountRegistrationSettings.DEFAULT_ACTIVATION_EMAIL_TEMPLATE)
                        .build());
        assertThat(settings.getTrainingAccountPasswordReset())
                .isEqualTo(new TrainingAccountPasswordResetSettings.Builder()
                        .enabled(false)
                        .requestEmailTemplate(TrainingAccountPasswordResetSettings.DEFAULT_REQUEST_EMAIL_TEMPLATE)
                        .resetEmailTemplate(TrainingAccountPasswordResetSettings.DEFAULT_RESET_EMAIL_TEMPLATE)
                        .build());

        Settings updated = settingClient.updateSettings(adminToken, new SettingUpdateData.Builder()
                .trainingAccountRegistration(new TrainingAccountRegistrationSettingsUpdateData.Builder()
                        .enabled(true)
                        .activationEmailTemplate(new EmailTemplateUpdateData.Builder()
                                .subject("Activate")
                                .build())
                        .build())
                .trainingAccountPasswordReset(new TrainingAccountPasswordResetSettingsUpdateData.Builder()
                        .requestEmailTemplate(new EmailTemplateUpdateData.Builder()
                                .body("Code: {{emailCode}}")
                                .build())
                        .build())
                .build());

        assertThat(updated.getTrainingAccountRegistration())
                .isEqualTo(new TrainingAccountRegistrationSettings.Builder()
                        .from(settings.getTrainingAccountRegistration())
                        .enabled(true)
                        .activationEmailTemplate(EmailTemplate.of(
                                "Activate",
                                TrainingAccountRegistrationSettings.DEFAULT_ACTIVATION_EMAIL_TEMPLATE.getBody()))
                        .build());
        assertThat(updated.getTrainingAccountPasswordReset())
                .isEqualTo(new TrainingAccountPasswordResetSettings.Builder()
                        .from(settings.getTrainingAccountPasswordReset())
                        .requestEmailTemplate(EmailTemplate.of(
                                TrainingAccountPasswordResetSettings.DEFAULT_REQUEST_EMAIL_TEMPLATE.getSubject(),
                                "Code: {{emailCode}}"))
                        .build());
        assertThat(settingClient.getSettings(adminToken)).isEqualTo(updated);
    }

    @Test
    void update_get_session_settings() {
        settingClient.updateSettings(adminToken, new SettingUpdateData.Builder()
                .session(new SessionSettingsUpdateData.Builder().maxConcurrentSessionsPerUser(5).build())
                .build());
        Settings updated = settingClient.updateSettings(adminToken, new SettingUpdateData.Builder()
                .session(new SessionSettingsUpdateData.Builder().disableLogout(true).build())
                .build());

        assertThat(updated.getSession()).isEqualTo(new SessionSettings.Builder()
                .disableLogout(true)
                .maxConcurrentSessionsPerUser(5)
                .build());
        assertThat(settingClient.getSettings(adminToken)).isEqualTo(updated);
    }

    @Test
    void update_get_google_analytics_settings() {
        Settings settings = settingClient.getSettings(adminToken);
        assertThat(settings.getTrainingGoogleAnalytics().getTrackingId()).isEmpty();

        Settings updated = settingClient.updateSettings(adminToken, new SettingUpdateData.Builder()
                .trainingGoogleAnalytics(new TrainingGoogleAnalyticsSettingsUpdateData.Builder()
                        .trackingId("G-TEST")
                        .build())
                .build());

        assertThat(updated.getTrainingGoogleAnalytics().getTrackingId()).contains("G-TEST");
        assertThat(settingClient.getSettings(adminToken)).isEqualTo(updated);
    }

    @Test
    void update_settings__bad_request() throws Exception {
        Settings before = settingClient.getSettings(adminToken);

        assertBadRequest(() -> settingClient.updateSettings(adminToken, new SettingUpdateData.Builder()
                .app(new AppSettingsUpdateData.Builder().name("").build())
                .build()))
                .hasMessageContaining("App name cannot be empty");

        assertBadRequest(() -> settingClient.updateSettings(adminToken, new SettingUpdateData.Builder()
                .trainingAccountRegistration(new TrainingAccountRegistrationSettingsUpdateData.Builder()
                        .recaptchaEnabled(true)
                        .build())
                .build()))
                .hasMessageContaining("reCAPTCHA cannot be enabled without the recaptcha config");

        assertBadRequest(() -> settingClient.updateSettings(adminToken, new SettingUpdateData.Builder()
                .trainingAccountRegistration(new TrainingAccountRegistrationSettingsUpdateData.Builder()
                        .activationEmailTemplate(new EmailTemplateUpdateData.Builder().body("No code").build())
                        .build())
                .build()))
                .hasMessageContaining("Email body must contain {{emailCode}}");

        assertBadRequest(() -> settingClient.updateSettings(adminToken, new SettingUpdateData.Builder()
                .trainingAccountPasswordReset(new TrainingAccountPasswordResetSettingsUpdateData.Builder()
                        .requestEmailTemplate(new EmailTemplateUpdateData.Builder().body("No code").build())
                        .build())
                .build()))
                .hasMessageContaining("Email body must contain {{emailCode}}");

        String path = "/api/v2/settings";
        assertNullRejected(adminToken, path, "{\"app\": null}", "app");
        assertNullRejected(adminToken, path, "{\"app\": {\"name\": \"New\", \"footer\": null}}", "app.footer");
        assertNullRejected(
                adminToken,
                path,
                "{\"trainingAccountRegistration\": {\"activationEmailTemplate\": {\"body\": null}}}",
                "trainingAccountRegistration.activationEmailTemplate.body");

        assertThat(settingClient.getSettings(adminToken)).isEqualTo(before);
    }

    @Test
    void update_get_settings__access() {
        assertAccess(
                token -> settingClient.getSettings(token),
                token -> settingClient.updateSettings(token, new SettingUpdateData.Builder().build()))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);
    }
}

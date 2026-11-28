package judgels.setting;

import static judgels.setting.SettingStore.TRAINING_ACCOUNT_PASSWORD_RESET_ENABLED;
import static judgels.setting.SettingStore.TRAINING_ACCOUNT_REGISTRATION_ENABLED;
import static judgels.setting.SettingStore.TRAINING_GOOGLE_ANALYTICS_TRACKING_ID;

import io.dropwizard.hibernate.UnitOfWork;
import java.util.Optional;
import judgels.api.setting.AppSettings;
import judgels.api.setting.HomeSettings;
import judgels.api.setting.SettingUpdateData;
import judgels.api.setting.Settings;
import judgels.api.setting.TrainingAccountPasswordResetSettings;
import judgels.api.setting.TrainingAccountRegistrationSettings;
import judgels.api.setting.TrainingGoogleAnalyticsSettings;

public class SettingCreator {
    private final SettingStore settingStore;

    // Deprecated: the config these come from is only read to seed the settings, and goes away after 4.0.
    private final Optional<UserRegistrationConfiguration> userRegistrationConfig;
    private final Optional<UserResetPasswordConfiguration> userResetPasswordConfig;
    private final Optional<GoogleAnalyticsConfiguration> googleAnalyticsConfig;

    public SettingCreator(
            SettingStore settingStore,
            Optional<UserRegistrationConfiguration> userRegistrationConfig,
            Optional<UserResetPasswordConfiguration> userResetPasswordConfig,
            Optional<GoogleAnalyticsConfiguration> googleAnalyticsConfig) {

        this.settingStore = settingStore;
        this.userRegistrationConfig = userRegistrationConfig;
        this.userResetPasswordConfig = userResetPasswordConfig;
        this.googleAnalyticsConfig = googleAnalyticsConfig;
    }

    @UnitOfWork
    public void initializeSettings() {
        Settings settings = settingStore.getSettings();
        AppSettings app = settings.getApp();
        HomeSettings home = settings.getHome();

        boolean appInitialized = !app.getName().isEmpty() && !app.getSlogan().isEmpty();
        boolean homeInitialized = !home.getBanner().isEmpty();

        SettingUpdateData.Builder data = new SettingUpdateData.Builder();
        if (!appInitialized) {
            data.app(new AppSettings.Builder()
                    .name(app.getName().isEmpty() ? AppSettings.DEFAULT_NAME : app.getName())
                    .slogan(app.getSlogan().isEmpty() ? AppSettings.DEFAULT_SLOGAN : app.getSlogan())
                    .announcement(app.getAnnouncement())
                    .footer(app.getFooter())
                    .build());
        }
        if (!homeInitialized) {
            data.home(new HomeSettings.Builder()
                    .banner(HomeSettings.DEFAULT_BANNER)
                    .build());
        }

        userRegistrationConfig
                .filter(UserRegistrationConfiguration::getEnabled)
                .filter(c -> !settingStore.hasSetting(TRAINING_ACCOUNT_REGISTRATION_ENABLED))
                .ifPresent(c -> data.trainingAccountRegistration(new TrainingAccountRegistrationSettings.Builder()
                        .enabled(true)
                        .recaptchaEnabled(c.getUseRecaptcha())
                        .activationEmailTemplate(c.getActivationEmailTemplate())
                        .build()));
        userResetPasswordConfig
                .filter(UserResetPasswordConfiguration::getEnabled)
                .filter(c -> !settingStore.hasSetting(TRAINING_ACCOUNT_PASSWORD_RESET_ENABLED))
                .ifPresent(c -> data.trainingAccountPasswordReset(new TrainingAccountPasswordResetSettings.Builder()
                        .enabled(true)
                        .requestEmailTemplate(c.getRequestEmailTemplate())
                        .resetEmailTemplate(c.getResetEmailTemplate())
                        .build()));
        googleAnalyticsConfig
                .filter(c -> !settingStore.hasSetting(TRAINING_GOOGLE_ANALYTICS_TRACKING_ID))
                .ifPresent(c -> data.trainingGoogleAnalytics(new TrainingGoogleAnalyticsSettings.Builder()
                        .trackingId(c.getTrackingId())
                        .build()));

        settingStore.updateSettings(data.build());
    }
}

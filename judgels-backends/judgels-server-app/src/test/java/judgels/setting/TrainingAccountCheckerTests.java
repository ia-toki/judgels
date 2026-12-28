package judgels.setting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.mockito.MockitoAnnotations.initMocks;

import java.util.Optional;
import judgels.api.setting.AppSettings;
import judgels.api.setting.HomeSettings;
import judgels.api.setting.SessionSettings;
import judgels.api.setting.Settings;
import judgels.api.setting.TrainingAccountPasswordResetSettings;
import judgels.api.setting.TrainingAccountRegistrationSettings;
import judgels.api.setting.TrainingGoogleAnalyticsSettings;
import judgels.core.mailer.Mailer;
import judgels.core.recaptcha.RecaptchaVerifier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;

class TrainingAccountCheckerTests {
    @Mock private SettingStore settingStore;
    @Mock private Mailer mailer;
    @Mock private RecaptchaVerifier recaptchaVerifier;

    @BeforeEach
    void before() {
        initMocks(this);

        when(recaptchaVerifier.getSiteKey()).thenReturn("site-key");
        when(settingStore.getSettings()).thenReturn(settingsWithEverythingOn());
    }

    @Test
    void everything_is_on_with_training_mailer_recaptcha_and_settings() {
        TrainingAccountChecker checker = createChecker(Optional.of(mailer), Optional.of(recaptchaVerifier), true);

        assertThat(checker.isRegistrationEnabled()).isTrue();
        assertThat(checker.isRegistrationRecaptchaEnabled()).isTrue();
        assertThat(checker.getRecaptchaSiteKey()).contains("site-key");
        assertThat(checker.isPasswordResetEnabled()).isTrue();
    }

    @Test
    void everything_is_off_when_training_is_off() {
        TrainingAccountChecker checker = createChecker(Optional.of(mailer), Optional.of(recaptchaVerifier), false);

        assertThat(checker.isRegistrationEnabled()).isFalse();
        assertThat(checker.isRegistrationRecaptchaEnabled()).isFalse();
        assertThat(checker.getRecaptchaSiteKey()).isEmpty();
        assertThat(checker.isPasswordResetEnabled()).isFalse();
    }

    @Test
    void everything_is_off_without_a_mailer() {
        TrainingAccountChecker checker = createChecker(Optional.empty(), Optional.of(recaptchaVerifier), true);

        assertThat(checker.isRegistrationEnabled()).isFalse();
        assertThat(checker.getRecaptchaSiteKey()).isEmpty();
        assertThat(checker.isPasswordResetEnabled()).isFalse();
    }

    @Test
    void recaptcha_is_off_without_the_recaptcha_config() {
        TrainingAccountChecker checker = createChecker(Optional.of(mailer), Optional.empty(), true);

        assertThat(checker.isRegistrationEnabled()).isTrue();
        assertThat(checker.isRegistrationRecaptchaEnabled()).isFalse();
        assertThat(checker.getRecaptchaSiteKey()).isEmpty();
    }

    private TrainingAccountChecker createChecker(
            Optional<Mailer> mailer,
            Optional<RecaptchaVerifier> recaptchaVerifier,
            boolean trainingEnabled) {

        return new TrainingAccountChecker(settingStore, mailer, recaptchaVerifier, trainingEnabled);
    }

    private static Settings settingsWithEverythingOn() {
        return new Settings.Builder()
                .app(new AppSettings.Builder()
                        .name(AppSettings.DEFAULT_NAME)
                        .slogan(AppSettings.DEFAULT_SLOGAN)
                        .build())
                .home(new HomeSettings.Builder()
                        .banner(HomeSettings.DEFAULT_BANNER)
                        .build())
                .session(new SessionSettings.Builder()
                        .disableLogout(false)
                        .maxConcurrentSessionsPerUser(-1)
                        .build())
                .trainingAccountRegistration(new TrainingAccountRegistrationSettings.Builder()
                        .enabled(true)
                        .recaptchaEnabled(true)
                        .activationEmailTemplate(TrainingAccountRegistrationSettings.DEFAULT_ACTIVATION_EMAIL_TEMPLATE)
                        .build())
                .trainingAccountPasswordReset(new TrainingAccountPasswordResetSettings.Builder()
                        .enabled(true)
                        .requestEmailTemplate(TrainingAccountPasswordResetSettings.DEFAULT_REQUEST_EMAIL_TEMPLATE)
                        .resetEmailTemplate(TrainingAccountPasswordResetSettings.DEFAULT_RESET_EMAIL_TEMPLATE)
                        .build())
                .trainingGoogleAnalytics(new TrainingGoogleAnalyticsSettings.Builder().build())
                .build();
    }
}

package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import judgels.BaseJudgelsApiIntegrationTests;
import judgels.api.session.Credentials;
import judgels.api.session.SessionWithRegistrationErrors;
import judgels.api.setting.SettingUpdateData;
import judgels.api.setting.TrainingAccountPasswordResetSettings;
import judgels.api.setting.TrainingAccountRegistrationSettings;
import judgels.api.training.account.AccountPasswordResetData;
import judgels.api.training.account.AccountRegistrationData;
import judgels.api.training.account.AccountRegistrationErrors;
import judgels.api.user.UserData;
import judgels.client.AccountClient;
import judgels.client.SessionClient;
import judgels.client.SettingClient;
import judgels.client.UserClient;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.subethamail.wiser.Wiser;

class AccountApiIntegrationTests extends BaseJudgelsApiIntegrationTests {
    private final AccountClient accountClient = createClient(AccountClient.class);
    private final SessionClient sessionClient = createClient(SessionClient.class);
    private final SettingClient settingClient = createClient(SettingClient.class);
    private final UserClient userClient = createClient(UserClient.class);

    private static Wiser wiser;

    @BeforeAll
    static void startMailServer() {
        wiser = new Wiser();
        wiser.setPort(9250);
        wiser.start();
    }

    @AfterAll
    static void stopMailServer() {
        wiser.stop();
    }

    @BeforeEach
    void before() {
        wiser.getMessages().clear();

        setRegistrationEnabled(true);
        setPasswordResetEnabled(true);
    }

    @Test
    void register_user__disabled() {
        setRegistrationEnabled(false);

        assertNotFound(() -> accountClient.registerUser(new AccountRegistrationData.Builder()
                .username("andi")
                .name("Andi")
                .password("pass")
                .email("andi@domain.com")
                .build()));
        assertNotFound(() -> accountClient.activateUser("code"));
        assertNotFound(() -> accountClient.resendActivationEmail("andi@domain.com"));
    }

    @Test
    void register_user__bad_request() {
        createUser("budi");

        assertBadRequest(() -> accountClient.registerUser(new AccountRegistrationData.Builder()
                .username("budi")
                .name("Budi")
                .password("pass")
                .email("caca@domain.com")
                .build()))
                .hasMessageContaining(AccountRegistrationErrors.USERNAME_ALREADY_EXISTS);

        assertBadRequest(() -> accountClient.registerUser(new AccountRegistrationData.Builder()
                .username("caca")
                .name("Budi")
                .password("pass")
                .email("budi@domain.com")
                .build()))
                .hasMessageContaining(AccountRegistrationErrors.EMAIL_ALREADY_EXISTS);
    }

    @Test
    void register_activate_user() {
        accountClient.registerUser(new AccountRegistrationData.Builder()
                .username("dudi")
                .name("Dudi")
                .password("pass")
                .email("dudi@domain.com")
                .build());
        Credentials credentials = Credentials.of("dudi", "pass");

        assertForbidden(() -> sessionClient.logIn(credentials))
                .hasMessageContaining(SessionWithRegistrationErrors.USER_NOT_ACTIVATED);

        String email = readEmail(0);
        String emailCode = extractEmailCode(email);

        accountClient.activateUser(emailCode);

        assertPermitted(() -> sessionClient.logIn(credentials));
    }

    @Test
    void resend_activation_email() {
        assertNotFound(() -> accountClient.resendActivationEmail("bogus"));

        accountClient.registerUser(new AccountRegistrationData.Builder()
                .username("eka")
                .name("Eka")
                .password("pass")
                .email("eka@domain.com")
                .build());

        String email = readEmail(0);
        String emailCode1 = extractEmailCode(email);

        assertPermitted(() -> accountClient.resendActivationEmail("eka@domain.com"));

        email = readEmail(1);
        String emailCode2 = extractEmailCode(email);
        assertThat(emailCode2).isEqualTo(emailCode1);

        assertPermitted(() -> accountClient.activateUser(emailCode2));

        // There is nothing left to activate.
        assertNotFound(() -> accountClient.resendActivationEmail("eka@domain.com"));
    }

    @Test
    void reset_password__disabled() {
        setPasswordResetEnabled(false);

        assertNotFound(() -> accountClient.requestResetPassword("andi@domain.com"));
        assertNotFound(() -> accountClient.resetPassword(AccountPasswordResetData.of("code", "newPass")));
    }

    @Test
    void reset_password() {
        // An unknown email is accepted too, so as not to reveal which emails are registered.
        assertPermitted(() -> accountClient.requestResetPassword("fani@domain.com"));

        userClient.createUser(adminToken, new UserData.Builder()
                .username("fani")
                .password("pass")
                .email("fani@domain.com")
                .build());

        accountClient.requestResetPassword("fani@domain.com");

        // Until the password is actually reset, the old one still works.
        assertPermitted(() -> sessionClient.logIn(Credentials.of("fani", "pass")));

        String email = readEmail(0);
        String emailCode = extractEmailCode(email);

        accountClient.requestResetPassword("fani@domain.com");

        String email2 = readEmail(1);
        String emailCode2 = extractEmailCode(email2);

        // The first code has not expired, so it is sent again.
        assertThat(emailCode2).isEqualTo(emailCode);

        accountClient.resetPassword(AccountPasswordResetData.of(emailCode, "newPass"));

        readEmail(2);

        assertPermitted(() -> sessionClient.logIn(Credentials.of("fani", "newPass")));
        assertForbidden(() -> sessionClient.logIn(Credentials.of("fani", "pass")));

        accountClient.requestResetPassword("fani@domain.com");

        String email3 = readEmail(3);
        String emailCode3 = extractEmailCode(email3);

        // The first code has been used, so a new one is sent.
        assertThat(emailCode3).isNotEqualTo(emailCode2);
    }

    private void setRegistrationEnabled(boolean enabled) {
        settingClient.updateSettings(adminToken, new SettingUpdateData.Builder()
                .trainingAccountRegistration(new TrainingAccountRegistrationSettings.Builder()
                        .enabled(enabled)
                        .recaptchaEnabled(false)
                        .activationEmailTemplate(TrainingAccountRegistrationSettings.DEFAULT_ACTIVATION_EMAIL_TEMPLATE)
                        .build())
                .build());
    }

    private void setPasswordResetEnabled(boolean enabled) {
        settingClient.updateSettings(adminToken, new SettingUpdateData.Builder()
                .trainingAccountPasswordReset(new TrainingAccountPasswordResetSettings.Builder()
                        .enabled(enabled)
                        .requestEmailTemplate(TrainingAccountPasswordResetSettings.DEFAULT_REQUEST_EMAIL_TEMPLATE)
                        .resetEmailTemplate(TrainingAccountPasswordResetSettings.DEFAULT_RESET_EMAIL_TEMPLATE)
                        .build())
                .build());
    }

    private String readEmail(int index) {
        await()
                .atMost(30, TimeUnit.SECONDS)
                .pollInterval(50, TimeUnit.MILLISECONDS)
                .until(() -> wiser.getMessages().size() > index);

        return new String(wiser.getMessages().get(index).getData());
    }

    private static String extractEmailCode(String email) {
        Pattern pattern = Pattern.compile("^.*#(\\w*)#.*$", Pattern.DOTALL);
        Matcher matcher = pattern.matcher(email);
        matcher.matches();
        return matcher.group(1);
    }
}

package judgels.training.account;

import dagger.Module;
import dagger.Provides;
import jakarta.inject.Singleton;
import java.util.Optional;
import judgels.core.mailer.Mailer;
import judgels.session.SessionStore;
import judgels.setting.SettingStore;
import judgels.user.UserStore;

@Module
public class AccountPasswordResetModule {
    @Provides
    @Singleton
    AccountPasswordResetter accountPasswordResetter(
            UserStore userStore,
            SessionStore sessionStore,
            AccountPasswordResetStore accountPasswordResetStore,
            SettingStore settingStore,
            Optional<Mailer> mailer) {

        return new AccountPasswordResetter(
                userStore,
                sessionStore,
                accountPasswordResetStore,
                new AccountPasswordResetMailer(mailer, settingStore));
    }
}

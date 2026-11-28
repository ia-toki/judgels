package judgels.api.user.web;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.util.Optional;
import java.util.Set;
import judgels.api.profile.Profile;
import judgels.api.user.role.UserRole;
import org.immutables.value.Value;

@Value.Immutable
@JsonDeserialize(as = ImmutableUserWebConfig.class)
public interface UserWebConfig {
    String getAppName();
    String getAppSlogan();
    Optional<String> getAppAnnouncement();
    Optional<String> getAppFooter();
    String getHomeBanner();
    Optional<String> getGoogleAuthClientId();
    Optional<String> getRecaptchaSiteKey();
    boolean getRatingEnabled();
    boolean getTrainingEnabled();
    boolean getTrainingAccountRegistrationEnabled();
    boolean getTrainingAccountPasswordResetEnabled();
    Optional<String> getTrainingGoogleAnalyticsTrackingId();
    Set<UserRole> getRoles();
    Optional<Profile> getProfile();

    class Builder extends ImmutableUserWebConfig.Builder {}
}

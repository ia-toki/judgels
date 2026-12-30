package judgels.api.profile;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.util.Optional;
import judgels.api.user.rating.UserRating;
import org.immutables.value.Value;

@Value.Immutable
@JsonDeserialize(as = ImmutableProfileDetails.class)
public interface ProfileDetails {
    String getUserJid();
    String getUsername();
    Optional<UserRating> getRating();
    Optional<String> getCountry();
    Optional<String> getName();

    class Builder extends ImmutableProfileDetails.Builder {}
}

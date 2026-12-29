package judgels.api.user;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.util.Map;
import java.util.Set;
import judgels.api.profile.Profile;
import org.immutables.value.Value;

@Value.Immutable
@JsonDeserialize(as = ImmutableUsersAddResponse.class)
public interface UsersAddResponse {
    Map<String, Profile> getAddedProfilesMap();
    Map<String, Profile> getAlreadyAddedProfilesMap();
    Set<String> getUnknownUsernames();

    class Builder extends ImmutableUsersAddResponse.Builder {}
}

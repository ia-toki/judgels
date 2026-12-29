package judgels.api.user;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.util.Map;
import java.util.Set;
import judgels.api.profile.Profile;
import org.immutables.value.Value;

@Value.Immutable
@JsonDeserialize(as = ImmutableUsersRemoveResponse.class)
public interface UsersRemoveResponse {
    Map<String, Profile> getRemovedProfilesMap();
    Set<String> getNotMemberUsernames();
    Set<String> getUnknownUsernames();

    class Builder extends ImmutableUsersRemoveResponse.Builder {}
}

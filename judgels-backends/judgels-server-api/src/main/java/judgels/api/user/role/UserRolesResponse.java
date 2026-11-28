package judgels.api.user.role;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.util.Map;
import judgels.api.profile.Profile;
import judgels.persistence.api.Page;
import org.immutables.value.Value;

@Value.Immutable
@JsonDeserialize(as = ImmutableUserRolesResponse.class)
public interface UserRolesResponse {
    Page<UserWithRoles> getData();
    Map<String, Profile> getProfilesMap();

    class Builder extends ImmutableUserRolesResponse.Builder {}
}

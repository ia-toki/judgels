package judgels.api.user;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.util.Optional;
import org.immutables.value.Value;

@Value.Immutable
@JsonDeserialize(as = ImmutableUserUpdateData.class)
public interface UserUpdateData {
    Optional<String> getUsername();
    Optional<String> getPassword();
    Optional<String> getEmail();

    class Builder extends ImmutableUserUpdateData.Builder {}
}

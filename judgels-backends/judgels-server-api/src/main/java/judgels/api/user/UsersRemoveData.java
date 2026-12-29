package judgels.api.user;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.util.Set;
import org.immutables.value.Value;

@Value.Immutable
@JsonDeserialize(as = ImmutableUsersRemoveData.class)
public interface UsersRemoveData {
    Set<String> getUsernames();

    class Builder extends ImmutableUsersRemoveData.Builder {}
}

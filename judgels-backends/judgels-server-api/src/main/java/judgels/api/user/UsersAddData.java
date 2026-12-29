package judgels.api.user;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.util.Set;
import org.immutables.value.Value;

@Value.Immutable
@JsonDeserialize(as = ImmutableUsersAddData.class)
public interface UsersAddData {
    Set<String> getUsernames();

    class Builder extends ImmutableUsersAddData.Builder {}
}

package judgels.api.setting;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.util.Optional;
import judgels.core.api.PartialUpdateData;
import org.immutables.value.Value;

@Value.Immutable
@JsonDeserialize(as = ImmutableSessionSettingsUpdateData.class)
public interface SessionSettingsUpdateData extends PartialUpdateData {
    Optional<Boolean> getDisableLogout();
    Optional<Integer> getMaxConcurrentSessionsPerUser();

    class Builder extends ImmutableSessionSettingsUpdateData.Builder {}
}

package judgels.api.setting;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.util.Optional;
import judgels.core.api.PartialUpdateData;
import org.immutables.value.Value;

@Value.Immutable
@JsonDeserialize(as = ImmutableHomeSettingsUpdateData.class)
public interface HomeSettingsUpdateData extends PartialUpdateData {
    Optional<String> getBanner();

    class Builder extends ImmutableHomeSettingsUpdateData.Builder {}
}

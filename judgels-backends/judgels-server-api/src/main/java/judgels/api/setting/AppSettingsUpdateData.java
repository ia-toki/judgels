package judgels.api.setting;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.util.Optional;
import judgels.core.api.PartialUpdateData;
import org.immutables.value.Value;

@Value.Immutable
@JsonDeserialize(as = ImmutableAppSettingsUpdateData.class)
public interface AppSettingsUpdateData extends PartialUpdateData {
    Optional<String> getName();
    Optional<String> getSlogan();
    Optional<String> getAnnouncement();
    Optional<String> getFooter();

    class Builder extends ImmutableAppSettingsUpdateData.Builder {}
}

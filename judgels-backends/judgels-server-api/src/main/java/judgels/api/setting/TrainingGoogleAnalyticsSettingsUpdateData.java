package judgels.api.setting;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.util.Optional;
import judgels.core.api.PartialUpdateData;
import org.immutables.value.Value;

@Value.Immutable
@JsonDeserialize(as = ImmutableTrainingGoogleAnalyticsSettingsUpdateData.class)
public interface TrainingGoogleAnalyticsSettingsUpdateData extends PartialUpdateData {
    Optional<String> getTrackingId();

    class Builder extends ImmutableTrainingGoogleAnalyticsSettingsUpdateData.Builder {}
}

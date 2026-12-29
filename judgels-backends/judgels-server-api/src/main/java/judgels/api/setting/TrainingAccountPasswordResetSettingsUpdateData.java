package judgels.api.setting;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.util.Optional;
import judgels.core.api.PartialUpdateData;
import org.immutables.value.Value;

@Value.Immutable
@JsonDeserialize(as = ImmutableTrainingAccountPasswordResetSettingsUpdateData.class)
public interface TrainingAccountPasswordResetSettingsUpdateData extends PartialUpdateData {
    Optional<Boolean> getEnabled();
    Optional<EmailTemplateUpdateData> getRequestEmailTemplate();
    Optional<EmailTemplateUpdateData> getResetEmailTemplate();

    class Builder extends ImmutableTrainingAccountPasswordResetSettingsUpdateData.Builder {}
}

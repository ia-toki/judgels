package judgels.api.setting;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.util.Optional;
import judgels.core.api.PartialUpdateData;
import org.immutables.value.Value;

@Value.Immutable
@JsonDeserialize(as = ImmutableTrainingAccountRegistrationSettingsUpdateData.class)
public interface TrainingAccountRegistrationSettingsUpdateData extends PartialUpdateData {
    Optional<Boolean> getEnabled();
    Optional<Boolean> getRecaptchaEnabled();
    Optional<EmailTemplateUpdateData> getActivationEmailTemplate();

    class Builder extends ImmutableTrainingAccountRegistrationSettingsUpdateData.Builder {}
}

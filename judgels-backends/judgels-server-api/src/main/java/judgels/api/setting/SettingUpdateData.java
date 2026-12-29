package judgels.api.setting;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.util.Optional;
import judgels.core.api.PartialUpdateData;
import org.immutables.value.Value;

@Value.Immutable
@JsonDeserialize(as = ImmutableSettingUpdateData.class)
public interface SettingUpdateData extends PartialUpdateData {
    Optional<AppSettingsUpdateData> getApp();
    Optional<HomeSettingsUpdateData> getHome();
    Optional<SessionSettingsUpdateData> getSession();
    Optional<TrainingAccountRegistrationSettingsUpdateData> getTrainingAccountRegistration();
    Optional<TrainingAccountPasswordResetSettingsUpdateData> getTrainingAccountPasswordReset();
    Optional<TrainingGoogleAnalyticsSettingsUpdateData> getTrainingGoogleAnalytics();

    class Builder extends ImmutableSettingUpdateData.Builder {}
}

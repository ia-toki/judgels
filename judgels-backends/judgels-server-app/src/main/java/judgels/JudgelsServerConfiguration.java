package judgels;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.nio.file.Path;
import java.util.Optional;
import judgels.core.auth.AuthConfiguration;
import judgels.core.mailer.MailerConfiguration;
import judgels.core.messaging.RabbitMQConfiguration;
import judgels.core.recaptcha.RecaptchaConfiguration;
import judgels.grading.JudgelsServerGradingConfiguration;
import judgels.rating.RatingConfiguration;
import judgels.training.TrainingConfiguration;
import judgels.user.superadmin.SuperadminConfiguration;
import org.immutables.value.Value;

@Value.Immutable
@JsonDeserialize(as = ImmutableJudgelsServerConfiguration.class)
public interface JudgelsServerConfiguration {
    Path getBaseDataDir();

    @JsonProperty("auth")
    Optional<AuthConfiguration> getAuthConfig();

    @JsonProperty("rabbitmq")
    Optional<RabbitMQConfiguration> getRabbitMQConfig();

    @JsonProperty("mailer")
    Optional<MailerConfiguration> getMailerConfig();

    @JsonProperty("recaptcha")
    Optional<RecaptchaConfiguration> getRecaptchaConfig();

    @JsonProperty("superadmin")
    Optional<SuperadminConfiguration> getSuperadminConfig();

    @JsonProperty("grading")
    JudgelsServerGradingConfiguration getGradingConfig();

    @JsonProperty("rating")
    Optional<RatingConfiguration> getRatingConfig();

    @JsonProperty("training")
    Optional<TrainingConfiguration> getTrainingConfig();

    class Builder extends ImmutableJudgelsServerConfiguration.Builder {}
}

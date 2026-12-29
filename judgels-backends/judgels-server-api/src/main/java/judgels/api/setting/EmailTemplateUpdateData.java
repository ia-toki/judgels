package judgels.api.setting;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.util.Optional;
import judgels.core.api.PartialUpdateData;
import org.immutables.value.Value;

@Value.Immutable
@JsonDeserialize(as = ImmutableEmailTemplateUpdateData.class)
public interface EmailTemplateUpdateData extends PartialUpdateData {
    Optional<String> getSubject();
    Optional<String> getBody();

    class Builder extends ImmutableEmailTemplateUpdateData.Builder {}
}

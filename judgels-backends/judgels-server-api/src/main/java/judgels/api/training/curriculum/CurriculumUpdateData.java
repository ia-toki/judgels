package judgels.api.training.curriculum;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.util.Optional;
import judgels.core.api.PartialUpdateData;
import org.immutables.value.Value;

@Value.Immutable
@JsonDeserialize(as = ImmutableCurriculumUpdateData.class)
public interface CurriculumUpdateData extends PartialUpdateData {
    Optional<String> getName();
    Optional<String> getDescription();

    class Builder extends ImmutableCurriculumUpdateData.Builder {}
}

package judgels.api.catalog.problem;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.util.Optional;
import judgels.core.api.PartialUpdateData;
import org.immutables.value.Value;

@Value.Immutable
@JsonDeserialize(as = ImmutableProblemUpdateData.class)
public interface ProblemUpdateData extends PartialUpdateData {
    Optional<String> getSlug();
    Optional<String> getAdditionalNote();

    class Builder extends ImmutableProblemUpdateData.Builder {}
}

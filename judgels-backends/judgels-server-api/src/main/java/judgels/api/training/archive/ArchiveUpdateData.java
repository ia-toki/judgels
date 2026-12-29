package judgels.api.training.archive;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.util.Optional;
import judgels.core.api.PartialUpdateData;
import org.immutables.value.Value;

@Value.Immutable
@JsonDeserialize(as = ImmutableArchiveUpdateData.class)
public interface ArchiveUpdateData extends PartialUpdateData {
    Optional<String> getSlug();
    Optional<String> getName();
    Optional<String> getCategory();
    Optional<String> getDescription();

    class Builder extends ImmutableArchiveUpdateData.Builder {}
}

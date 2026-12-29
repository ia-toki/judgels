package judgels.api.training.chapter;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.util.Optional;
import judgels.core.api.PartialUpdateData;
import org.immutables.value.Value;

@Value.Immutable
@JsonDeserialize(as = ImmutableChapterUpdateData.class)
public interface ChapterUpdateData extends PartialUpdateData {
    Optional<String> getSlug();
    Optional<String> getName();

    class Builder extends ImmutableChapterUpdateData.Builder {}
}

package judgels.api.training.chapter;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import org.immutables.value.Value;

@Value.Immutable
@JsonDeserialize(as = ImmutableChapterCreateData.class)
public interface ChapterCreateData {
    String getSlug();
    String getName();

    class Builder extends ImmutableChapterCreateData.Builder {}
}

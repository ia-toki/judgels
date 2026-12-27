package judgels.api.training.chapter;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import org.immutables.value.Value;

@Value.Immutable
@JsonDeserialize(as = ImmutableChapterInfo.class)
public interface ChapterInfo {
    String getSlug();
    String getName();

    class Builder extends ImmutableChapterInfo.Builder {}
}

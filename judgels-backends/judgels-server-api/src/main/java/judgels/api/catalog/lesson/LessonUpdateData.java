package judgels.api.catalog.lesson;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.util.Optional;
import judgels.core.api.PartialUpdateData;
import org.immutables.value.Value;

@Value.Immutable
@JsonDeserialize(as = ImmutableLessonUpdateData.class)
public interface LessonUpdateData extends PartialUpdateData {
    Optional<String> getSlug();
    Optional<String> getAdditionalNote();

    class Builder extends ImmutableLessonUpdateData.Builder {}
}

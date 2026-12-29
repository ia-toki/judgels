package judgels.api.training.course.chapter;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import org.immutables.value.Value;

@Value.Immutable
@JsonDeserialize(as = ImmutableCourseChapterData.class)
public interface CourseChapterData {
    String getAlias();
    String getSlug();

    class Builder extends ImmutableCourseChapterData.Builder {}
}

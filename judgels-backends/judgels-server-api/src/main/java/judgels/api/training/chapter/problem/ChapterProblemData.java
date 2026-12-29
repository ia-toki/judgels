package judgels.api.training.chapter.problem;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.util.Optional;
import judgels.api.catalog.problem.ProblemType;
import org.immutables.value.Value;

@Value.Immutable
@JsonDeserialize(as = ImmutableChapterProblemData.class)
public interface ChapterProblemData {
    String getAlias();
    String getSlug();
    Optional<ProblemType> getType();

    class Builder extends ImmutableChapterProblemData.Builder {}
}

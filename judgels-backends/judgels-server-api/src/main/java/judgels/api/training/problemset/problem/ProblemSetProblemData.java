package judgels.api.training.problemset.problem;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.util.List;
import java.util.Optional;
import judgels.api.catalog.problem.ProblemType;
import org.immutables.value.Value;

@Value.Immutable
@JsonDeserialize(as = ImmutableProblemSetProblemData.class)
public interface ProblemSetProblemData {
    String getAlias();
    String getSlug();
    Optional<ProblemType> getType();
    List<String> getContestSlugs();

    class Builder extends ImmutableProblemSetProblemData.Builder {}
}

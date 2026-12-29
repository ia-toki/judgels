package judgels.api.training.problemset;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.time.Instant;
import java.util.Optional;
import judgels.core.api.PartialUpdateData;
import org.immutables.value.Value;

@Value.Immutable
@JsonDeserialize(as = ImmutableProblemSetUpdateData.class)
public interface ProblemSetUpdateData extends PartialUpdateData {
    Optional<String> getSlug();
    Optional<String> getName();
    Optional<String> getArchiveSlug();
    Optional<String> getDescription();
    Optional<Instant> getContestTime();

    class Builder extends ImmutableProblemSetUpdateData.Builder {}
}

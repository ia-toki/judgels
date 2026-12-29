package judgels.api.contest;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.immutables.value.Value;

@Value.Immutable
@JsonDeserialize(as = ImmutableContestCreateData.class)
public interface ContestCreateData {
    String getSlug();
    Optional<String> getName();
    Optional<ContestStyle> getStyle();
    Optional<Instant> getBeginTime();
    Optional<Duration> getDuration();

    class Builder extends ImmutableContestCreateData.Builder {}
}

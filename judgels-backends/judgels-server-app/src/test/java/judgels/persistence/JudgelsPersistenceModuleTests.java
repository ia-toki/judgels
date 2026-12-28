package judgels.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;

class JudgelsPersistenceModuleTests {
    @Test
    void clock_ticks_in_whole_milliseconds() {
        Clock clock = new JudgelsPersistenceModule().clock();

        Instant instant = clock.instant();

        assertThat(instant).isEqualTo(instant.truncatedTo(ChronoUnit.MILLIS));
    }
}

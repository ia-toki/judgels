package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import judgels.BaseJudgelsApiIntegrationTests;
import judgels.api.user.User;
import judgels.api.user.rating.UserRating;
import judgels.api.user.rating.UserRatingEvent;
import judgels.api.user.rating.UserRatingUpdateData;
import judgels.client.UserRatingClient;
import org.junit.jupiter.api.Test;

class UserRatingApiIntegrationTests extends BaseJudgelsApiIntegrationTests {
    private final UserRatingClient ratingClient = createClient(UserRatingClient.class);

    @Test
    void update_get_ratings() {
        User andi = createUser("andi");
        User budi = createUser("budi");

        Instant firstTime = Instant.ofEpochSecond(10);
        ratingClient.updateRatings(adminToken, new UserRatingUpdateData.Builder()
                .time(firstTime)
                .eventJid("open-contest-1-jid")
                .putRatingsMap(andi.getJid(), UserRating.of(2000, 1000))
                .putRatingsMap(budi.getJid(), UserRating.of(10, 20))
                .build());

        Instant secondTime = Instant.ofEpochSecond(100);
        ratingClient.updateRatings(adminToken, new UserRatingUpdateData.Builder()
                .time(secondTime)
                .eventJid("open-contest-2-jid")
                .putRatingsMap(andi.getJid(), UserRating.of(3000, 1500))
                .build());

        assertThat(ratingClient.getRatingHistory("andi")).containsExactly(
                new UserRatingEvent.Builder()
                        .time(secondTime)
                        .eventJid("open-contest-2-jid")
                        .rating(UserRating.of(3000, 1500))
                        .build(),
                new UserRatingEvent.Builder()
                        .time(firstTime)
                        .eventJid("open-contest-1-jid")
                        .rating(UserRating.of(2000, 1000))
                        .build());

        assertThat(ratingClient.getRatingHistory("budi")).containsExactly(
                new UserRatingEvent.Builder()
                        .time(firstTime)
                        .eventJid("open-contest-1-jid")
                        .rating(UserRating.of(10, 20))
                        .build());
    }

    @Test
    void update_ratings__bad_request() {
        User caca = createUser("caca");

        assertBadRequest(() -> ratingClient.updateRatings(adminToken, new UserRatingUpdateData.Builder()
                .time(Instant.ofEpochSecond(1000))
                .eventJid("open-contest-3-jid")
                .putRatingsMap(caca.getJid(), UserRating.of(10, 20))
                .putRatingsMap("bogus", UserRating.of(10, 20))
                .build()))
                .hasMessageContaining("Users not found: bogus");

        assertThat(ratingClient.getRatingHistory("caca")).isEmpty();
    }

    @Test
    void get_rating_history__not_found() {
        assertNotFound(() -> ratingClient.getRatingHistory("bogus")).hasMessageContaining("User 'bogus' not found.");
    }

    @Test
    void update_ratings__access() {
        assertAccess(token -> ratingClient.updateRatings(token, new UserRatingUpdateData.Builder()
                .time(Instant.now())
                .eventJid("event-jid")
                .build()))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);
    }
}

package judgels.api;

import static judgels.api.contest.module.ContestModuleType.REGISTRATION;
import static org.assertj.core.api.Assertions.assertThat;

import judgels.api.contest.Contest;
import judgels.api.contest.rating.ContestRating;
import judgels.api.user.rating.UserRating;
import judgels.client.ContestRatingClient;
import org.junit.jupiter.api.Test;

/** The rating changes of a finished contest are covered in {@link ContestFlowIntegrationTests}. */
class ContestRatingApiIntegrationTests extends BaseContestApiIntegrationTests {
    private final ContestRatingClient ratingClient = createClient(ContestRatingClient.class);

    @Test
    void get_contests_pending_rating() {
        Contest contest = buildContest().modules(REGISTRATION).build();
        assertThat(ratingClient.getContestsPendingRating(adminToken).getData()).isEmpty();

        beginContest(contest);
        assertThat(ratingClient.getContestsPendingRating(adminToken).getData()).isEmpty();

        endContest(contest);
        assertThat(ratingClient.getContestsPendingRating(adminToken).getData())
                .extracting(Contest::getJid)
                .containsExactly(contest.getJid());

        disableModule(contest, REGISTRATION);
        assertThat(ratingClient.getContestsPendingRating(adminToken).getData()).isEmpty();
    }

    @Test
    void get_rating_history() {
        assertThat(ratingClient.getRatingHistory(USER_A).getData())
                .extracting(ContestRating::getRating)
                .containsExactly(UserRating.of(2000, 2000));
        assertThat(ratingClient.getRatingHistory(USER).getData()).isEmpty();
    }

    @Test
    void get_rating_history__not_found() {
        assertNotFound(() -> ratingClient.getRatingHistory("bogus")).hasMessageContaining("User 'bogus' not found.");
    }

    @Test
    void get_contests_pending_rating__access() {
        assertAccess(token -> ratingClient.getContestsPendingRating(token))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);
    }
}

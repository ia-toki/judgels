package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import judgels.api.contest.Contest;
import judgels.api.contest.history.ContestHistoryEvent;
import judgels.api.contest.module.ContestModuleType;
import judgels.api.user.User;
import judgels.api.user.rating.UserRating;
import judgels.api.user.rating.UserRatingUpdateData;
import judgels.client.ContestHistoryClient;
import judgels.client.UserRatingClient;
import org.junit.jupiter.api.Test;

class ContestHistoryApiIntegrationTests extends BaseContestApiIntegrationTests {
    private final ContestHistoryClient historyClient = createClient(ContestHistoryClient.class);
    private final UserRatingClient userRatingClient = createClient(UserRatingClient.class);

    @Test
    void get_public_history() {
        var empty = historyClient.getPublicHistory(CONTESTANT);
        assertThat(empty.getData()).isEmpty();
        assertThat(empty.getContestsMap()).isEmpty();

        Contest contest = buildContest()
                .modules(ContestModuleType.REGISTRATION)
                .contestants(CONTESTANT, CONTESTANT_A)
                .ended()
                .build();
        setFinalRank(contest, contestant, 3);
        setFinalRank(contest, contestantA, 0);

        userRatingClient.updateRatings(adminToken, new UserRatingUpdateData.Builder()
                .time(Instant.ofEpochSecond(100))
                .eventJid(contest.getJid())
                .putRatingsMap(contestant.getJid(), UserRating.of(1500, 1400))
                .build());

        var history = historyClient.getPublicHistory(CONTESTANT);
        assertThat(history.getData()).containsExactly(new ContestHistoryEvent.Builder()
                .contestJid(contest.getJid())
                .rank(3)
                .rating(UserRating.of(1500, 1400))
                .build());
        assertThat(history.getContestsMap()).containsOnlyKeys(contest.getJid());
        assertThat(history.getContestsMap().get(contest.getJid()).getSlug()).isEqualTo(contest.getSlug());

        assertThat(historyClient.getPublicHistory(CONTESTANT_A).getData())
                .containsExactly(new ContestHistoryEvent.Builder()
                        .contestJid(contest.getJid())
                        .rank(0)
                        .build());
    }

    @Test
    void get_public_history__not_found() {
        assertNotFound(() -> historyClient.getPublicHistory("bogus")).hasMessageContaining("User 'bogus' not found.");
    }

    // No API sets the final rank.
    private static void setFinalRank(Contest contest, User user, int rank) {
        executeSql(
                "UPDATE uriel_contest_contestant SET finalRank = ? WHERE contestJid = ? AND userJid = ?",
                rank,
                contest.getJid(),
                user.getJid());
    }
}

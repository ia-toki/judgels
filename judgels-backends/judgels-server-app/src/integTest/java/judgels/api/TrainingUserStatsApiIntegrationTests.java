package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;

import judgels.api.training.stats.UserStats;
import judgels.client.TrainingUserStatsClient;
import org.junit.jupiter.api.Test;

/** The stats of users who have solved problems are covered in {@link TrainingFlowIntegrationTests}. */
class TrainingUserStatsApiIntegrationTests extends BaseTrainingApiIntegrationTests {
    private final TrainingUserStatsClient userStatsClient = createClient(TrainingUserStatsClient.class);

    @Test
    void get_user_stats__without_submissions() {
        assertThat(userStatsClient.getUserStats(USER_A)).isEqualTo(new UserStats.Builder()
                .totalScores(0)
                .totalProblemsTried(0)
                .build());

        var response = userStatsClient.getTopUserStats(1, 10);
        assertThat(response.getData().getPage()).isEmpty();
        assertThat(response.getProfilesMap()).isEmpty();
    }

    @Test
    void get_top_user_stats__bad_request() {
        assertBadRequest(() -> userStatsClient.getTopUserStats(1, 0))
                .hasMessageContaining("Query param 'pageSize' must be at least 1");
        assertBadRequest(() -> userStatsClient.getTopUserStats(1, 1001))
                .hasMessageContaining("Query param 'pageSize' must be at most 1000");
        assertPermitted(() -> userStatsClient.getTopUserStats(1, 1000));
    }

    @Test
    void get_user_stats__not_found() {
        assertNotFound(() -> userStatsClient.getUserStats("bogus")).hasMessageContaining("User 'bogus' not found.");
    }
}

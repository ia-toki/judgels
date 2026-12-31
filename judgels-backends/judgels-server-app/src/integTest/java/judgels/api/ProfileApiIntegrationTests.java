package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import judgels.BaseJudgelsApiIntegrationTests;
import judgels.api.profile.Profile;
import judgels.api.profile.ProfileDetails;
import judgels.api.user.User;
import judgels.api.user.rating.UserRating;
import judgels.api.user.rating.UserRatingUpdateData;
import judgels.client.ProfileClient;
import judgels.client.UserClient;
import judgels.client.UserRatingClient;
import org.junit.jupiter.api.Test;

class ProfileApiIntegrationTests extends BaseJudgelsApiIntegrationTests {
    private final ProfileClient profileClient = createClient(ProfileClient.class);
    private final UserClient userClient = createClient(UserClient.class);
    private final UserRatingClient ratingClient = createClient(UserRatingClient.class);

    @Test
    void get_profiles() {
        User andi = createUser("andi");
        User budi = createUser("budi");
        User caca = createUser("caca");

        userClient.importUsers(adminToken, "username,name,country\n"
                + "andi,Andi,ID\n"
                + "caca,Caca,SG\n");

        ProfileDetails andiProfile = profileClient.getProfile(andi.getJid());
        assertThat(andiProfile).isEqualTo(new ProfileDetails.Builder()
                .userJid(andi.getJid())
                .username("andi")
                .country("ID")
                .name("Andi")
                .build());

        ProfileDetails budiProfile = profileClient.getProfile(budi.getJid());
        assertThat(budiProfile).isEqualTo(new ProfileDetails.Builder()
                .userJid(budi.getJid())
                .username("budi")
                .build());

        assertThat(profileClient.getProfileByUsername("andi")).isEqualTo(andiProfile);
        assertThat(profileClient.getProfileByUsername("budi")).isEqualTo(budiProfile);

        Instant firstTime = Instant.ofEpochSecond(10);
        ratingClient.updateRatings(adminToken, new UserRatingUpdateData.Builder()
                .time(firstTime)
                .eventJid("contest-1-jid")
                .putRatingsMap(andi.getJid(), UserRating.of(2000, 1000))
                .putRatingsMap(budi.getJid(), UserRating.of(1800, 1700))
                .build());

        Instant secondTime = Instant.ofEpochSecond(100);
        ratingClient.updateRatings(adminToken, new UserRatingUpdateData.Builder()
                .time(secondTime)
                .eventJid("contest-2-jid")
                .putRatingsMap(andi.getJid(), UserRating.of(2100, 1500))
                .putRatingsMap(budi.getJid(), UserRating.of(2700, 1800))
                .putRatingsMap(caca.getJid(), UserRating.of(2100, 1600))
                .build());

        andiProfile = profileClient.getProfile(andi.getJid());
        assertThat(andiProfile).isEqualTo(new ProfileDetails.Builder()
                .userJid(andi.getJid())
                .username("andi")
                .country("ID")
                .name("Andi")
                .rating(UserRating.of(2100, 1500))
                .build());

        budiProfile = profileClient.getProfile(budi.getJid());
        assertThat(budiProfile).isEqualTo(new ProfileDetails.Builder()
                .userJid(budi.getJid())
                .username("budi")
                .rating(UserRating.of(2700, 1800))
                .build());

        List<Profile> topProfiles = profileClient.getTopRatedProfiles().getPage();
        assertThat(topProfiles).containsExactly(
                new Profile.Builder()
                        .username("budi")
                        .rating(UserRating.of(2700, 1800))
                        .build(),
                new Profile.Builder()
                        .username("caca")
                        .country("SG")
                        .rating(UserRating.of(2100, 1600))
                        .build(),
                new Profile.Builder()
                        .username("andi")
                        .country("ID")
                        .rating(UserRating.of(2100, 1500))
                        .build());
    }

    // The limits are the same for every endpoint with pages, so they are tested only here.
    @Test
    void get_top_rated_profiles__bad_request() {
        assertBadRequest(() -> profileClient.getTopRatedProfiles(0, 10))
                .hasMessageContaining("Query param 'page' must be at least 1");
        assertBadRequest(() -> profileClient.getTopRatedProfiles(1, 0))
                .hasMessageContaining("Query param 'pageSize' must be at least 1");
        assertBadRequest(() -> profileClient.getTopRatedProfiles(1, 1001))
                .hasMessageContaining("Query param 'pageSize' must be at most 1000");
        assertPermitted(() -> profileClient.getTopRatedProfiles(1, 1000));
    }

    @Test
    void get_profile__not_found() {
        assertNotFound(() -> profileClient.getProfile("bogus")).hasMessageContaining("User 'bogus' not found.");
        assertNotFound(() -> profileClient.getProfileByUsername("bogus"))
                .hasMessageContaining("User 'bogus' not found.");
    }
}

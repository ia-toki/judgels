package judgels.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.Set;
import judgels.api.profile.Profile;
import judgels.profile.ProfileStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class UserBatchEditorTests {
    private final UserStore userStore = mock(UserStore.class);
    private final ProfileStore profileStore = mock(ProfileStore.class);
    private final UserBatchEditor editor = new UserBatchEditor(userStore, profileStore);

    // MySQL matches usernames case-insensitively, unlike the database of the integration tests.
    @BeforeEach
    void before() {
        when(userStore.translateUsernamesToJids(any())).thenReturn(Map.of("andi", "andiJid"));
        when(profileStore.getProfiles(any())).thenReturn(Map.of(
                "andiJid", new Profile.Builder().username("andi").build()));
    }

    @Test
    void add_users__username_in_different_case() {
        var response = editor.addUsers(Set.of("ANDI", "bogus"), userJid -> true);
        assertThat(response.getAddedProfilesMap()).containsOnlyKeys("andi");
        assertThat(response.getUnknownUsernames()).containsExactly("bogus");
    }

    @Test
    void remove_users__username_in_different_case() {
        var response = editor.removeUsers(Set.of("ANDI", "bogus"), userJid -> true);
        assertThat(response.getRemovedProfilesMap()).containsOnlyKeys("andi");
        assertThat(response.getUnknownUsernames()).containsExactly("bogus");
    }
}

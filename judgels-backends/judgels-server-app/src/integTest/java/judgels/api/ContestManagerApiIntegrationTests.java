package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import judgels.api.contest.Contest;
import judgels.api.contest.manager.ContestManager;
import org.junit.jupiter.api.Test;

class ContestManagerApiIntegrationTests extends BaseContestApiIntegrationTests {
    @Test
    void add_remove_get_managers() {
        Contest contest = createContestWithRoles();

        var addResponse = managerClient.addManagers(adminToken, contest.getJid(), Set.of(USER, USER_A, "bogus"));
        assertThat(addResponse.getAddedManagerProfilesMap()).containsOnlyKeys(USER, USER_A);
        assertThat(addResponse.getAlreadyManagerProfilesMap()).isEmpty();

        addResponse = managerClient.addManagers(adminToken, contest.getJid(), Set.of(USER_A, USER_B));
        assertThat(addResponse.getAddedManagerProfilesMap()).containsOnlyKeys(USER_B);
        assertThat(addResponse.getAlreadyManagerProfilesMap()).containsOnlyKeys(USER_A);

        var removeResponse = managerClient.removeManagers(adminToken, contest.getJid(), Set.of(USER, USER_B, "bogus"));
        assertThat(removeResponse.getRemovedManagerProfilesMap()).containsOnlyKeys(USER, USER_B);

        for (String username : List.of(ADMIN, MANAGER)) {
            var response = managerClient.getManagers(tokenOf(username), contest.getJid());
            assertThat(response.getData().getPage()).as(username).containsExactly(
                    new ContestManager.Builder().userJid(userA.getJid()).build(),
                    new ContestManager.Builder().userJid(manager.getJid()).build());
            assertThat(response.getProfilesMap()).as(username).containsOnlyKeys(manager.getJid(), userA.getJid());
            assertThat(response.getConfig().getCanManage()).as(username).isEqualTo(username.equals(ADMIN));
        }
    }

    @Test
    void add_remove_managers__access() {
        Contest contest = createContestWithRoles();

        assertAccess(
                token -> managerClient.addManagers(token, contest.getJid(), Set.of(USER_A)),
                token -> managerClient.removeManagers(token, contest.getJid(), Set.of(USER_A)))
                .forbidden(MANAGER, SUPERVISOR, CONTESTANT, USER)
                .permitted(ADMIN);
    }

    @Test
    void get_managers__access() {
        Contest contest = createContestWithRoles();

        assertAccess(token -> managerClient.getManagers(token, contest.getJid()))
                .forbidden(SUPERVISOR, CONTESTANT, USER)
                .permitted(ADMIN, MANAGER);
    }
}

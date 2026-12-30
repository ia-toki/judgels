package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import judgels.api.contest.Contest;
import judgels.api.contest.manager.ContestManager;
import org.junit.jupiter.api.Test;

class ContestManagerApiIntegrationTests extends BaseContestApiIntegrationTests {
    @Test
    void add_remove_get_managers() {
        Contest contest = createContestWithRoles();

        var addResponse = managerClient.addManagers(adminToken, contest.getJid(), usersAddData(USER, USER_A, "bogus"));
        assertThat(addResponse.getAddedProfilesMap()).containsOnlyKeys(USER, USER_A);
        assertThat(addResponse.getAlreadyAddedProfilesMap()).isEmpty();
        assertThat(addResponse.getUnknownUsernames()).containsExactly("bogus");

        addResponse = managerClient.addManagers(adminToken, contest.getJid(), usersAddData(USER_A, USER_B));
        assertThat(addResponse.getAddedProfilesMap()).containsOnlyKeys(USER_B);
        assertThat(addResponse.getAlreadyAddedProfilesMap()).containsOnlyKeys(USER_A);
        assertThat(addResponse.getUnknownUsernames()).isEmpty();

        var removeResponse = managerClient
                .removeManagers(adminToken, contest.getJid(), usersRemoveData(USER, USER_B, CONTESTANT, "bogus"));
        assertThat(removeResponse.getRemovedProfilesMap()).containsOnlyKeys(USER, USER_B);
        assertThat(removeResponse.getNotMemberUsernames()).containsExactly(CONTESTANT);
        assertThat(removeResponse.getUnknownUsernames()).containsExactly("bogus");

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
                token -> managerClient.addManagers(token, contest.getJid(), usersAddData(USER_A)),
                token -> managerClient.removeManagers(token, contest.getJid(), usersRemoveData(USER_A)))
                .unauthorized(GUEST)
                .forbidden(MANAGER, SUPERVISOR, CONTESTANT, USER)
                .permitted(ADMIN);
    }

    @Test
    void get_managers__access() {
        Contest contest = createContestWithRoles();

        assertAccess(token -> managerClient.getManagers(token, contest.getJid()))
                .unauthorized(GUEST)
                .forbidden(SUPERVISOR, CONTESTANT, USER)
                .permitted(ADMIN, MANAGER);
    }
}

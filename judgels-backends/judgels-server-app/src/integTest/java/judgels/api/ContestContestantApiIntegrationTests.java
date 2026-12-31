package judgels.api;

import static judgels.api.contest.contestant.ContestContestantState.NONE;
import static judgels.api.contest.contestant.ContestContestantState.REGISTRABLE;
import static judgels.api.contest.contestant.ContestContestantState.REGISTRABLE_WRONG_DIVISION;
import static judgels.api.contest.contestant.ContestContestantState.REGISTRANT;
import static judgels.api.contest.contestant.ContestContestantStatus.APPROVED;
import static judgels.api.contest.module.ContestModuleType.DIVISION;
import static judgels.api.contest.module.ContestModuleType.HIDDEN;
import static judgels.api.contest.module.ContestModuleType.REGISTRATION;
import static judgels.api.contest.module.ContestModuleType.VIRTUAL;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.Set;
import judgels.api.contest.Contest;
import judgels.api.contest.contestant.ContestContestant;
import judgels.api.contest.contestant.ContestContestantState;
import judgels.api.contest.module.ContestModulesConfig;
import judgels.api.contest.module.DivisionModuleConfig;
import judgels.api.contest.module.VirtualModuleConfig;
import judgels.api.contest.supervisor.SupervisorManagementPermission;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ContestContestantApiIntegrationTests extends BaseContestApiIntegrationTests {
    private Contest contest;

    @BeforeEach
    void before() {
        contest = buildContest()
                .managers(MANAGER)
                .supervisorWithManagementPermissions(SUPERVISOR_A, SupervisorManagementPermission.CONTESTANT)
                .supervisors(SUPERVISOR_B)
                .build();
    }

    @Test
    void register_unregister_myself_as_contestant() {
        assertThat(getMyState(MANAGER)).isEqualTo(NONE);

        enableModule(contest, REGISTRATION);
        assertThat(getMyState(USER)).isEqualTo(REGISTRABLE);

        contestantClient.registerMyselfAsContestant(userToken, contest.getJid());
        assertThat(getMyState(USER)).isEqualTo(REGISTRANT);
        assertThat(getContestantJids()).containsExactly(user.getJid());

        contestantClient.unregisterMyselfAsContestant(userToken, contest.getJid());
        assertThat(getMyState(USER)).isEqualTo(REGISTRABLE);
        assertThat(getContestantJids()).isEmpty();

        contestantClient.registerMyselfAsContestant(userToken, contest.getJid());
        beginContest(contest);
        assertThat(getMyState(USER)).isEqualTo(ContestContestantState.CONTESTANT);
    }

    // User A is in division 1, user B is in division 2, and an unrated user counts as division 2.
    @Test
    void register_myself_as_contestant__with_division() {
        enableModule(contest, REGISTRATION);

        setDivision(new DivisionModuleConfig.Builder().division(1).build());
        assertThat(getMyState(USER)).isEqualTo(REGISTRABLE_WRONG_DIVISION);
        assertThat(getMyState(USER_A)).isEqualTo(REGISTRABLE);
        assertThat(getMyState(USER_B)).isEqualTo(REGISTRABLE_WRONG_DIVISION);

        setDivision(new DivisionModuleConfig.Builder().division(2).build());
        assertThat(getMyState(USER)).isEqualTo(REGISTRABLE);
        assertThat(getMyState(USER_A)).isEqualTo(REGISTRABLE_WRONG_DIVISION);
        assertThat(getMyState(USER_B)).isEqualTo(REGISTRABLE);

        setDivision(new DivisionModuleConfig.Builder().division(2).allowHigherDivisionsUnofficially(true).build());
        assertThat(getMyState(USER)).isEqualTo(REGISTRABLE);
        assertThat(getMyState(USER_A)).isEqualTo(REGISTRABLE);
        assertThat(getMyState(USER_B)).isEqualTo(REGISTRABLE);

        contestantClient.registerMyselfAsContestant(userAToken, contest.getJid());
        assertThat(getMyState(USER_A)).isEqualTo(REGISTRANT);
    }

    @Test
    void start_reset_virtual_contest() {
        enableModule(contest, VIRTUAL, new ContestModulesConfig.Builder()
                .virtual(new VirtualModuleConfig.Builder().virtualDuration(Duration.ofHours(2)).build())
                .build());
        contestantClient.addContestants(supervisorAToken, contest.getJid(), usersAddData(USER));

        beginContest(contest);
        assertThat(getContestant().getContestStartTime()).isEmpty();

        contestClient.startVirtualContest(userToken, contest.getJid());
        assertThat(getContestant().getContestStartTime()).isPresent();

        contestClient.resetVirtualContest(managerToken, contest.getJid());
        assertThat(getContestant().getContestStartTime()).isEmpty();
        assertThat(getMyState(USER)).isEqualTo(ContestContestantState.CONTESTANT);
    }

    @Test
    void add_remove_get_contestants() {
        var addResponse = contestantClient
                .addContestants(supervisorAToken, contest.getJid(), usersAddData(USER, USER_A, "bogus"));
        assertThat(addResponse.getAddedProfilesMap()).containsOnlyKeys(USER, USER_A);
        assertThat(addResponse.getAlreadyAddedProfilesMap()).isEmpty();
        assertThat(addResponse.getUnknownUsernames()).containsExactly("bogus");

        addResponse = contestantClient.addContestants(supervisorAToken, contest.getJid(), usersAddData(USER_A, USER_B));
        assertThat(addResponse.getAddedProfilesMap()).containsOnlyKeys(USER_B);
        assertThat(addResponse.getAlreadyAddedProfilesMap()).containsOnlyKeys(USER_A);
        assertThat(addResponse.getUnknownUsernames()).isEmpty();

        var removeResponse = contestantClient
                .removeContestants(supervisorAToken, contest.getJid(), usersRemoveData(USER_A, CONTESTANT, "bogus"));
        assertThat(removeResponse.getRemovedProfilesMap()).containsOnlyKeys(USER_A);
        assertThat(removeResponse.getNotMemberUsernames()).containsExactly(CONTESTANT);
        assertThat(removeResponse.getUnknownUsernames()).containsExactly("bogus");

        for (String username : List.of(ADMIN, MANAGER, SUPERVISOR_A, SUPERVISOR_B)) {
            var response = contestantClient.getContestants(tokenOf(username), contest.getJid());
            assertThat(response.getData().getPage()).as(username).containsExactly(
                    new ContestContestant.Builder().userJid(userB.getJid()).status(APPROVED).build(),
                    new ContestContestant.Builder().userJid(user.getJid()).status(APPROVED).build());
            assertThat(response.getProfilesMap()).as(username).containsOnlyKeys(user.getJid(), userB.getJid());
            assertThat(response.getConfig().getCanManage()).as(username).isEqualTo(!username.equals(SUPERVISOR_B));
        }

        var approvedResponse = contestantClient.getApprovedContestants(userToken, contest.getJid());
        assertThat(approvedResponse.getData()).containsExactlyInAnyOrder(user.getJid(), userB.getJid());
        assertThat(approvedResponse.getProfilesMap()).containsOnlyKeys(user.getJid(), userB.getJid());
        assertThat(contestantClient.getApprovedContestantsCount(userToken, contest.getJid())).isEqualTo(2);
    }

    @Test
    void register_myself_as_contestant__forbidden() {
        addContestant(CONTESTANT);

        AccessAssert register = assertAccess(
                token -> contestantClient.registerMyselfAsContestant(token, contest.getJid()));

        register.forbidden(ADMIN, MANAGER, SUPERVISOR_A, SUPERVISOR_B, CONTESTANT, USER);

        enableModule(contest, REGISTRATION);
        setDivision(new DivisionModuleConfig.Builder().division(1).build());
        register
                .forbidden(USER, USER_B)
                .permitted(USER_A);
        disableModule(contest, DIVISION);

        enableModule(contest, HIDDEN);
        register.forbidden(USER);
        disableModule(contest, HIDDEN);

        endContest(contest);
        register.forbidden(USER);
    }

    @Test
    void unregister_myself_as_contestant__forbidden() {
        addContestant(CONTESTANT);

        AccessAssert unregister = assertAccess(
                token -> contestantClient.unregisterMyselfAsContestant(token, contest.getJid()));

        unregister.forbidden(ADMIN, MANAGER, SUPERVISOR_A, SUPERVISOR_B, CONTESTANT, USER);

        enableModule(contest, REGISTRATION);
        beginContest(contest);
        unregister.forbidden(CONTESTANT);

        endContest(contest);
        unregister.forbidden(CONTESTANT);
    }

    @Test
    void add_remove_contestants__access() {
        addContestant(CONTESTANT);

        assertAccess(
                token -> contestantClient.addContestants(token, contest.getJid(), usersAddData(USER_A)),
                token -> contestantClient.removeContestants(token, contest.getJid(), usersRemoveData(USER_A)))
                .unauthorized(GUEST)
                .forbidden(SUPERVISOR_B, CONTESTANT, USER)
                .permitted(ADMIN, MANAGER, SUPERVISOR_A);
    }

    @Test
    void get_contestants__access() {
        addContestant(CONTESTANT);

        assertAccess(token -> contestantClient.getContestants(token, contest.getJid()))
                .unauthorized(GUEST)
                .forbidden(CONTESTANT, USER)
                .permitted(ADMIN, MANAGER, SUPERVISOR_A, SUPERVISOR_B);
    }

    @Test
    void get_approved_contestants_my_state__access() {
        addContestant(CONTESTANT);

        AccessAssert get = assertAccess(
                token -> contestantClient.getApprovedContestants(token, contest.getJid()),
                token -> contestantClient.getApprovedContestantsCount(token, contest.getJid()),
                token -> contestantClient.getMyContestantState(token, contest.getJid()));

        get
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN, MANAGER, SUPERVISOR_A, SUPERVISOR_B, CONTESTANT);

        enableModule(contest, REGISTRATION);
        get.permitted(USER);

        enableModule(contest, HIDDEN);
        get
                .forbidden(SUPERVISOR_A, SUPERVISOR_B, CONTESTANT, USER)
                .permitted(ADMIN, MANAGER);
    }

    @Test
    void register_myself_as_contestant__access() {
        addContestant(CONTESTANT);
        enableModule(contest, REGISTRATION);

        AccessAssert register = assertAccess(
                token -> contestantClient.registerMyselfAsContestant(token, contest.getJid()));

        register
                .unauthorized(GUEST)
                .forbidden(ADMIN, MANAGER, SUPERVISOR_A, SUPERVISOR_B, CONTESTANT)
                .permitted(USER);
        removeContestant(USER);

        beginContest(contest);
        register.permitted(USER);
    }

    @Test
    void unregister_myself_as_contestant__access() {
        addContestant(CONTESTANT);
        enableModule(contest, REGISTRATION);

        assertAccess(token -> contestantClient.unregisterMyselfAsContestant(token, contest.getJid()))
                .unauthorized(GUEST)
                .forbidden(ADMIN, MANAGER, SUPERVISOR_A, SUPERVISOR_B, USER)
                .permitted(CONTESTANT);
    }

    private void setDivision(DivisionModuleConfig config) {
        enableModule(contest, DIVISION, new ContestModulesConfig.Builder().division(config).build());
    }

    private ContestContestantState getMyState(String username) {
        return contestantClient.getMyContestantState(tokenOf(username), contest.getJid());
    }

    private ContestContestant getContestant() {
        List<ContestContestant> contestants =
                contestantClient.getContestants(supervisorAToken, contest.getJid()).getData().getPage();
        assertThat(contestants).hasSize(1);
        return contestants.get(0);
    }

    private Set<String> getContestantJids() {
        return contestantClient.getApprovedContestants(supervisorAToken, contest.getJid()).getProfilesMap().keySet();
    }

    private void addContestant(String username) {
        contestantClient.addContestants(supervisorAToken, contest.getJid(), usersAddData(username));
    }

    private void removeContestant(String username) {
        contestantClient.removeContestants(supervisorAToken, contest.getJid(), usersRemoveData(username));
    }
}

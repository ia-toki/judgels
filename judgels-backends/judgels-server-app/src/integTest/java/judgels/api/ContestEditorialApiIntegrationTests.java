package judgels.api;

import static judgels.api.contest.module.ContestModuleType.EDITORIAL;
import static judgels.api.contest.module.ContestModuleType.HIDDEN;
import static judgels.api.contest.module.ContestModuleType.REGISTRATION;
import static org.assertj.core.api.Assertions.assertThat;

import judgels.api.contest.Contest;
import judgels.api.contest.module.ContestModulesConfig;
import judgels.api.contest.module.EditorialModuleConfig;
import judgels.client.ContestEditorialClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ContestEditorialApiIntegrationTests extends BaseContestApiIntegrationTests {
    private final ContestEditorialClient editorialClient = createClient(ContestEditorialClient.class);

    private Contest contest;

    @BeforeEach
    void before() {
        contest = buildContestWithRoles()
                .ended()
                .modules(REGISTRATION)
                .problems(
                        "A", PROBLEM_1_SLUG,
                        "B", PROBLEM_2_SLUG)
                .build();
    }

    @Test
    void get_editorial() {
        createProblemEditorial(MANAGER, problem1);

        enableModule(contest, EDITORIAL, new ContestModulesConfig.Builder()
                .editorial(new EditorialModuleConfig.Builder()
                        .preface("<p>This contest brought to you by [user:userA]</p>")
                        .build())
                .build());

        var response = editorialClient.getEditorial(null, contest.getJid());
        assertThat(response.getPreface()).contains("<p>This contest brought to you by [user:userA]</p>");
        assertThat(response.getProblemsMap()).containsOnlyKeys(problem1.getJid(), problem2.getJid());
        assertThat(response.getProblemEditorialsMap()).containsKeys(problem1.getJid());
        assertThat(response.getProblemMetadatasMap()).containsKeys(problem1.getJid(), problem2.getJid());
        assertThat(response.getProfilesMap()).containsOnlyKeys(userA.getJid());
    }

    @Test
    void get_editorial__forbidden() {
        AccessAssert getEditorial = assertAccess(token -> editorialClient.getEditorial(token, contest.getJid()));

        beginContest(contest);
        enableModule(contest, EDITORIAL, new ContestModulesConfig.Builder()
                .editorial(EditorialModuleConfig.DEFAULT)
                .build());
        getEditorial.forbidden(ADMIN, USER, GUEST);

        endContest(contest);
        disableModule(contest, EDITORIAL);
        getEditorial.forbidden(ADMIN, USER, GUEST);
    }

    @Test
    void get_editorial__access() {
        enableModule(contest, EDITORIAL, new ContestModulesConfig.Builder()
                .editorial(EditorialModuleConfig.DEFAULT)
                .build());

        AccessAssert getEditorial = assertAccess(token -> editorialClient.getEditorial(token, contest.getJid()));

        getEditorial.permitted(ADMIN, MANAGER, SUPERVISOR, CONTESTANT, USER, GUEST);

        disableModule(contest, REGISTRATION);
        getEditorial
                .forbidden(USER, GUEST)
                .permitted(ADMIN, MANAGER, SUPERVISOR, CONTESTANT);

        enableModule(contest, HIDDEN);
        getEditorial
                .forbidden(SUPERVISOR, CONTESTANT, USER, GUEST)
                .permitted(ADMIN, MANAGER);
    }
}

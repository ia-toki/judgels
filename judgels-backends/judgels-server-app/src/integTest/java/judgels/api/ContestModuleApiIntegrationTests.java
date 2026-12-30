package judgels.api;

import static judgels.api.contest.module.ContestModuleType.CLARIFICATION;
import static judgels.api.contest.module.ContestModuleType.REGISTRATION;
import static judgels.api.contest.module.ContestModuleType.VIRTUAL;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import judgels.api.contest.Contest;
import judgels.api.contest.module.ContestModulesConfig;
import judgels.api.contest.module.ScoreboardModuleConfig;
import judgels.api.contest.module.VirtualModuleConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ContestModuleApiIntegrationTests extends BaseContestApiIntegrationTests {
    private Contest contest;

    @BeforeEach
    void before() {
        contest = createContestWithRoles();
    }

    @Test
    void enable_disable_get_modules() {
        moduleClient.enableModule(managerToken, contest.getJid(), REGISTRATION);
        moduleClient.enableModule(managerToken, contest.getJid(), CLARIFICATION);

        assertThat(moduleClient.getModules(managerToken, contest.getJid()))
                .containsExactlyInAnyOrder(CLARIFICATION, REGISTRATION);

        moduleClient.disableModule(managerToken, contest.getJid(), REGISTRATION);
        moduleClient.enableModule(managerToken, contest.getJid(), VIRTUAL);

        assertThat(moduleClient.getModules(managerToken, contest.getJid()))
                .containsExactlyInAnyOrder(CLARIFICATION, VIRTUAL);
    }

    @Test
    void set_get_config() {
        moduleClient.enableModule(managerToken, contest.getJid(), VIRTUAL);

        ContestModulesConfig config = moduleClient.getModulesConfig(managerToken, contest.getJid());
        assertThat(config.getVirtual()).isPresent();

        config = new ContestModulesConfig.Builder()
                .from(config)
                .virtual(new VirtualModuleConfig.Builder().virtualDuration(Duration.ofHours(3)).build())
                .build();

        moduleClient.setModulesConfig(managerToken, contest.getJid(), config);
        assertThat(moduleClient.getModulesConfig(managerToken, contest.getJid())).isEqualTo(config);
    }

    @Test
    void set_config__partial() {
        moduleClient.enableModule(managerToken, contest.getJid(), VIRTUAL);
        moduleClient.setModulesConfig(managerToken, contest.getJid(), new ContestModulesConfig.Builder()
                .scoreboard(new ScoreboardModuleConfig.Builder().isIncognitoScoreboard(true).build())
                .build());

        moduleClient.setModulesConfig(managerToken, contest.getJid(), new ContestModulesConfig.Builder()
                .virtual(new VirtualModuleConfig.Builder().virtualDuration(Duration.ofHours(3)).build())
                .build());

        ContestModulesConfig config = moduleClient.getModulesConfig(managerToken, contest.getJid());
        assertThat(config.getScoreboard()).contains(new ScoreboardModuleConfig.Builder()
                .isIncognitoScoreboard(true)
                .build());
        assertThat(config.getVirtual()).contains(new VirtualModuleConfig.Builder()
                .virtualDuration(Duration.ofHours(3))
                .build());
    }

    @Test
    void set_config__bad_request() {
        moduleClient.enableModule(managerToken, contest.getJid(), VIRTUAL);
        ContestModulesConfig config = moduleClient.getModulesConfig(managerToken, contest.getJid());

        assertBadRequest(() -> moduleClient.setModulesConfig(
                managerToken, contest.getJid(), new ContestModulesConfig.Builder()
                        .virtual(new VirtualModuleConfig.Builder().virtualDuration(Duration.ofHours(-3)).build())
                        .build()))
                .hasMessageContaining("Field 'virtual.virtualDuration' cannot be negative.");

        assertThat(moduleClient.getModulesConfig(managerToken, contest.getJid())).isEqualTo(config);
    }

    @Test
    void enable_disable_module_set_config__access() {
        assertAccess(
                token -> moduleClient.enableModule(token, contest.getJid(), VIRTUAL),
                token -> moduleClient.disableModule(token, contest.getJid(), VIRTUAL),
                token -> moduleClient.setModulesConfig(
                        token,
                        contest.getJid(),
                        new ContestModulesConfig.Builder().build()))
                .unauthorized(GUEST)
                .forbidden(SUPERVISOR, CONTESTANT, USER)
                .permitted(ADMIN, MANAGER);
    }

    @Test
    void get_modules__access() {
        AccessAssert getModules = assertAccess(token -> moduleClient.getModules(token, contest.getJid()));

        getModules
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN, MANAGER, SUPERVISOR, CONTESTANT);

        enableModule(contest, REGISTRATION);
        getModules.permitted(USER);
    }

    @Test
    void get_config__access() {
        assertAccess(token -> moduleClient.getModulesConfig(token, contest.getJid()))
                .unauthorized(GUEST)
                .forbidden(CONTESTANT, USER)
                .permitted(ADMIN, MANAGER, SUPERVISOR);
    }
}

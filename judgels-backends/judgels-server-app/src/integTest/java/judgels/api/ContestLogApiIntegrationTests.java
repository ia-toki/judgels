package judgels.api;

import static judgels.api.contest.module.ContestModuleType.CLARIFICATION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.awaitility.Awaitility.await;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import judgels.api.contest.Contest;
import judgels.api.contest.clarification.ContestClarification;
import judgels.api.contest.clarification.ContestClarificationData;
import judgels.api.contest.log.ContestLog;
import judgels.client.ContestClarificationClient;
import judgels.client.ContestLogClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ContestLogApiIntegrationTests extends BaseContestApiIntegrationTests {
    private final ContestLogClient logClient = createClient(ContestLogClient.class);
    private final ContestClarificationClient clarificationClient = createClient(ContestClarificationClient.class);

    private Contest contest;

    @BeforeEach
    void before() {
        contest = buildContestWithRoles()
                .begun()
                .problems("A", PROBLEM_1_SLUG)
                .modules(CLARIFICATION)
                .build();
    }

    @Test
    void get_logs() {
        ContestClarification clarification = clarificationClient
                .createClarification(contestantToken, contest.getJid(), new ContestClarificationData.Builder()
                        .topicJid(problem1.getJid())
                        .title("Title")
                        .question("Question")
                        .build());

        createContest();

        // Logs are written in the background, every few seconds.
        await().atMost(7, TimeUnit.SECONDS).until(() -> getLogs(null, null).size() == 8);

        assertThat(getLogs(null, null))
                .extracting(
                        ContestLog::getUserJid,
                        ContestLog::getEvent,
                        ContestLog::getObject,
                        ContestLog::getProblemJid)
                .containsExactly(
                        tuple(
                                contestant.getJid(),
                                "CREATE_CLARIFICATION",
                                Optional.of(clarification.getJid()),
                                Optional.of(problem1.getJid())),
                        tuple(manager.getJid(), "ENABLE_MODULE", Optional.of("CLARIFICATION"), Optional.empty()),
                        tuple(manager.getJid(), "SET_PROBLEMS", Optional.empty(), Optional.empty()),
                        tuple(manager.getJid(), "ADD_CONTESTANTS", Optional.empty(), Optional.empty()),
                        tuple(manager.getJid(), "ADD_SUPERVISORS", Optional.empty(), Optional.empty()),
                        tuple(admin.getJid(), "ADD_MANAGERS", Optional.empty(), Optional.empty()),
                        tuple(admin.getJid(), "UPDATE_CONTEST", Optional.empty(), Optional.empty()),
                        tuple(admin.getJid(), "CREATE_CONTEST", Optional.empty(), Optional.empty()));
        assertThat(getLogs(null, null)).extracting(ContestLog::getContestJid).containsOnly(contest.getJid());

        assertThat(getLogs(MANAGER, null))
                .extracting(ContestLog::getEvent)
                .containsExactly("ENABLE_MODULE", "SET_PROBLEMS", "ADD_CONTESTANTS", "ADD_SUPERVISORS");
        assertThat(getLogs(null, "A"))
                .extracting(ContestLog::getEvent)
                .containsExactly("CREATE_CLARIFICATION");

        var config = logClient.getLogs(managerToken, contest.getJid(), null).getConfig();
        assertThat(config.getUserJids()).containsExactlyInAnyOrder(
                contestant.getJid(),
                supervisor.getJid(),
                manager.getJid(),
                admin.getJid());
        assertThat(config.getProblemJids()).containsExactly(problem1.getJid());
    }

    @Test
    void get_logs__not_found() {
        assertNotFound(() -> getLogs("bogus", null)).hasMessageContaining("User 'bogus' not found.");
        assertNotFound(() -> getLogs(null, "bogus")).hasMessageContaining("Problem 'bogus' not found.");
    }

    @Test
    void get_logs__access() {
        assertAccess(token -> logClient.getLogs(token, contest.getJid(), null))
                .unauthorized(GUEST)
                .forbidden(SUPERVISOR, CONTESTANT, USER)
                .permitted(ADMIN, MANAGER);
    }

    private List<ContestLog> getLogs(String username, String problemAlias) {
        var params = new ContestLogClient.GetLogsParams();
        params.username = username;
        params.problemAlias = problemAlias;
        return logClient.getLogs(managerToken, contest.getJid(), params).getData().getPage();
    }
}

package judgels.api;

import static judgels.api.contest.module.ContestModuleType.PAUSE;
import static judgels.api.contest.module.ContestModuleType.REGISTRATION;
import static judgels.api.contest.module.ContestModuleType.VIRTUAL;
import static org.assertj.core.api.Assertions.assertThat;

import com.google.common.collect.Lists;
import feign.Response;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import judgels.api.catalog.problem.Problem;
import judgels.api.contest.Contest;
import judgels.api.contest.module.ContestModulesConfig;
import judgels.api.contest.module.VirtualModuleConfig;
import judgels.api.contest.problem.ContestProblemData;
import judgels.api.contest.problem.ContestProblemStatus;
import judgels.api.contest.submission.ContestSubmissionConfig;
import judgels.api.contest.submission.programming.ContestUserProblemSubmissionsResponse;
import judgels.api.contest.supervisor.SupervisorManagementPermission;
import judgels.api.submission.programming.Grading;
import judgels.api.submission.programming.Submission;
import judgels.client.ContestSubmissionClient;
import judgels.grading.api.SourceFile;
import judgels.grading.api.Verdict;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ContestSubmissionApiIntegrationTests extends BaseContestApiIntegrationTests {
    private final ContestSubmissionClient submissionClient = createClient(ContestSubmissionClient.class);

    private Contest contest;

    @BeforeEach
    void before() {
        contest = buildContestWithRoles()
                .begun()
                .supervisorWithManagementPermissions(SUPERVISOR_A, SupervisorManagementPermission.SUBMISSION)
                .supervisors(SUPERVISOR_B)
                .contestants(CONTESTANT_A, CONTESTANT_B)
                .problems(
                        "A", PROBLEM_1_SLUG,
                        "B", PROBLEM_2_SLUG)
                .modules(REGISTRATION)
                .build();

        updateProblemStatement(MANAGER, problem1, "Problem 1", "text");
    }

    @Test
    void submit_get_graded_regrade_submission() {
        Submission submission = submit(CONTESTANT_A, problem1, "wa-40.cpp");
        assertThat(submission.getUserJid()).isEqualTo(contestantA.getJid());
        assertThat(submission.getProblemJid()).isEqualTo(problem1.getJid());
        assertThat(submission.getContainerJid()).isEqualTo(contest.getJid());
        assertThat(submission.getGradingEngine()).isEqualTo("Batch");
        assertThat(submission.getGradingLanguage()).isEqualTo("Cpp11");

        Grading grading = awaitGrading(submission);
        assertThat(grading.getVerdict()).isEqualTo(Verdict.WRONG_ANSWER);
        assertThat(grading.getScore()).isEqualTo(40);

        var response =
                submissionClient.getSubmissionWithSourceById(contestantAToken, submission.getId());
        assertThat(response.getData().getSubmission().getLatestGrading().get().getJid()).isEqualTo(grading.getJid());
        SourceFile source = response.getData().getSource().get().getSubmissionFiles().get("source");
        assertThat(source.getName()).isEqualTo("wa-40.cpp");
        assertThat(source.getContent()).isEqualTo("int main() {}".getBytes());
        assertThat(response.getProfile().getUsername()).isEqualTo(CONTESTANT_A);
        assertThat(response.getProblemName()).isEqualTo("Problem 1");
        assertThat(response.getProblemAlias()).isEqualTo("A");
        assertThat(response.getContainerName()).isEqualTo(contest.getName());

        submissionClient.regradeSubmission(supervisorAToken, submission.getJid());
        Grading regrading = awaitGrading(submission);
        assertThat(regrading.getJid()).isNotEqualTo(grading.getJid());
        assertThat(regrading.getVerdict()).isEqualTo(Verdict.WRONG_ANSWER);

        submissionClient.regradeSubmissions(supervisorAToken, contest.getJid(), null);
        assertThat(awaitGrading(submission).getJid()).isNotEqualTo(regrading.getJid());
    }

    @Test
    void get_submissions__as_supervisor() {
        submit(CONTESTANT_A, problem1, "ac.cpp");
        submit(CONTESTANT_B, problem2, "ac.cpp");

        List<String> participantJids =
                List.of(contestantA.getJid(), contestantB.getJid(), supervisorA.getJid(), supervisorB.getJid());

        for (String username : List.of(ADMIN, MANAGER, SUPERVISOR_A, SUPERVISOR_B)) {
            var response = submissionClient.getSubmissions(tokenOf(username), contest.getJid(), null);

            assertThat(response.getData().getPage()).as(username)
                    .extracting(Submission::getUserJid)
                    .containsExactly(contestantB.getJid(), contestantA.getJid());
            assertThat(response.getProfilesMap()).as(username).containsOnlyKeys(participantJids);
            assertThat(response.getProblemAliasesMap()).as(username)
                    .isEqualTo(Map.of(problem1.getJid(), "A", problem2.getJid(), "B"));
            assertThat(response.getConfig()).as(username).isEqualTo(new ContestSubmissionConfig.Builder()
                    .canSupervise(true)
                    .canManage(!username.equals(SUPERVISOR_B))
                    .userJids(participantJids)
                    .problemJids(List.of(problem1.getJid(), problem2.getJid()))
                    .build());
        }
    }

    @Test
    void get_submissions__as_contestant() {
        submit(CONTESTANT_A, problem1, "ac.cpp");
        submit(CONTESTANT_B, problem2, "ac.cpp");

        var response = submissionClient.getSubmissions(contestantAToken, contest.getJid(), null);
        assertThat(response.getData().getPage())
                .extracting(Submission::getUserJid)
                .containsExactly(contestantA.getJid());
        assertThat(response.getProfilesMap()).containsOnlyKeys(contestantA.getJid());
        assertThat(response.getProblemAliasesMap()).isEqualTo(Map.of(problem1.getJid(), "A"));
        assertThat(response.getConfig()).isEqualTo(new ContestSubmissionConfig.Builder()
                .canSupervise(false)
                .canManage(false)
                .build());
    }

    @Test
    void get_submissions__with_filters() {
        Submission a1 = submit(CONTESTANT_A, problem1, "ac.cpp");
        Submission b2 = submit(CONTESTANT_B, problem2, "ac.cpp");
        Submission a2 = submit(CONTESTANT_A, problem2, "ac.cpp");
        Submission b1 = submit(CONTESTANT_B, problem1, "ac.cpp");

        assertThat(getSubmissionJids(CONTESTANT_A, null)).containsExactly(a2.getJid(), a1.getJid());
        assertThat(getSubmissionJids(null, "A")).containsExactly(b1.getJid(), a1.getJid());
        assertThat(getSubmissionJids(CONTESTANT_B, "B")).containsExactly(b2.getJid());
    }

    @Test
    void get_other_user_submissions() {
        submit(CONTESTANT_A, problem1, "wa.cpp");
        Submission latest = submit(CONTESTANT_A, problem1, "ac.cpp");
        awaitGrading(latest);


        assertForbidden(() -> getUserProblemSubmissions(CONTESTANT_B));


        endContest(contest);

        var response = getUserProblemSubmissions(CONTESTANT_B);
        assertThat(response.getData()).extracting(Submission::getJid).containsExactly(latest.getJid());
        assertThat(response.getLatestSubmissionSource()).isPresent();
        assertForbidden(() -> submissionClient.getSubmissionWithSourceById(contestantBToken, latest.getId()));


        assertThat(getUserProblemSubmissions(SUPERVISOR_A).getData()).hasSize(2);
    }

    @Test
    void download_submissions() throws IOException {
        Submission a = submit(CONTESTANT_A, problem1, "wa-40.cpp");
        Submission b = submit(CONTESTANT_B, problem2, "ac.cpp");
        Submission c = submit(CONTESTANT_B, problem1, "ac.cpp");
        awaitGrading(a);
        awaitGrading(b);
        awaitGrading(c);

        try (var response = submissionClient.downloadSubmission(contestantAToken, a.getJid())) {
            assertThat(getZipEntryNames(response)).containsExactly(a.getId() + "/wa-40.cpp");
        }
        try (var response = submissionClient.downloadSubmission(contestantBToken, a.getJid())) {
            assertThat(response.status()).isEqualTo(403);
        }

        var params = new ContestSubmissionClient.DownloadSubmissionsParams();
        params.contestJid = contest.getJid();
        try (var response = submissionClient.downloadSubmissions(supervisorBToken, params)) {
            assertThat(getZipEntryNames(response)).containsExactlyInAnyOrder(
                    "A/" + a.getId() + "_contestantA_40_wa-40.cpp",
                    "B/" + b.getId() + "_contestantB_100_ac.cpp",
                    "A/" + c.getId() + "_contestantB_100_ac.cpp");
        }
        try (var response = submissionClient.downloadSubmissions(contestantAToken, params)) {
            assertThat(response.status()).isEqualTo(403);
        }

        params.lastSubmissionId = c.getId();
        try (var response = submissionClient.downloadSubmissions(supervisorBToken, params)) {
            assertThat(response.status()).isEqualTo(204);
        }
    }

    // These also check the reasons, because the contestant is shown them.

    @Test
    void create_submission__access() {
        contest = createUpcomingContest();

        assertPermitted(submitting(ADMIN, problem1));
        assertPermitted(submitting(MANAGER, problem1));
        assertForbidden(submitting(SUPERVISOR, problem1)).hasMessageContaining("You are not a contestant");
        assertForbidden(submitting(CONTESTANT, problem1)).hasMessageContaining("Contest has not started yet.");
        assertForbidden(submitting(USER, problem1)).hasMessageContaining("You are not a contestant");

        beginContest(contest);
        assertPermitted(submitting(CONTESTANT, problem2));
        assertForbidden(submitting(CONTESTANT, problem2)).hasMessageContaining("Submissions limit has been reached.");
        assertForbidden(submitting(CONTESTANT, problem3)).hasMessageContaining("Problem is closed.");

        enableModule(contest, PAUSE);
        assertPermitted(submitting(ADMIN, problem1));
        assertPermitted(submitting(MANAGER, problem1));
        assertForbidden(submitting(CONTESTANT, problem1)).hasMessageContaining("Contest is paused.");
        disableModule(contest, PAUSE);

        endContest(contest);
        for (String username : List.of(ADMIN, MANAGER, SUPERVISOR, CONTESTANT, USER)) {
            assertForbidden(submitting(username, problem1)).hasMessageContaining("Contest is over.");
        }
    }

    @Test
    void create_submission__access__virtual() {
        contest = createUpcomingContest();
        enableModule(contest, VIRTUAL, new ContestModulesConfig.Builder()
                .virtual(new VirtualModuleConfig.Builder().virtualDuration(Duration.ofHours(2)).build())
                .build());
        assertForbidden(submitting(CONTESTANT, problem1)).hasMessageContaining("Contest has not started yet.");

        beginContest(contest);
        assertForbidden(submitting(CONTESTANT, problem1)).hasMessageContaining("Contest has not started yet.");

        contestClient.startVirtualContest(contestantToken, contest.getJid());
        assertPermitted(submitting(CONTESTANT, problem1));

        // TODO(fushar): test finishing virtual contest

        endContest(contest);
        assertForbidden(submitting(CONTESTANT, problem1)).hasMessageContaining("Contest is over.");
    }

    @Test
    void regrade_submissions__access() {
        assertAccess(token -> submissionClient.regradeSubmissions(token, contest.getJid(), null))
                .forbidden(SUPERVISOR_B, CONTESTANT_A, USER)
                .permitted(ADMIN, MANAGER, SUPERVISOR_A);
    }

    private Submission submit(String username, Problem problem, String filename) {
        submissionClient.createSubmission(
                tokenOf(username),
                contest.getJid(),
                problem.getJid(),
                "Cpp11",
                sourceFile(filename));
        return submissionClient.getSubmissions(tokenOf(username), contest.getJid(), null).getData().getPage().get(0);
    }

    private Grading awaitGrading(Submission submission) {
        return awaitResult(
                () -> submissionClient.getSubmissionWithSourceById(managerToken, submission.getId())
                        .getData().getSubmission().getLatestGrading().get(),
                grading -> grading.getVerdict() != Verdict.PENDING);
    }

    private List<String> getSubmissionJids(String username, String problemAlias) {
        var params = new ContestSubmissionClient.GetSubmissionsParams();
        params.username = username;
        params.problemAlias = problemAlias;
        return Lists.transform(
                submissionClient.getSubmissions(adminToken, contest.getJid(), params).getData().getPage(),
                Submission::getJid);
    }

    private ContestUserProblemSubmissionsResponse getUserProblemSubmissions(String username) {
        return submissionClient.getUserProblemSubmissions(
                tokenOf(username),
                contest.getJid(),
                contestantA.getJid(),
                problem1.getJid());
    }

    private static List<String> getZipEntryNames(Response response) throws IOException {
        assertThat(response.status()).isEqualTo(200);
        List<String> names = new ArrayList<>();
        try (ZipInputStream zip = new ZipInputStream(response.body().asInputStream())) {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                names.add(entry.getName());
            }
        }
        return names;
    }

    private ThrowingCallable submitting(String username, Problem problem) {
        return () -> submit(username, problem, "ac.cpp");
    }

    private Contest createUpcomingContest() {
        Contest contest = buildContestWithRoles()
                .modules(REGISTRATION)
                .build();
        problemClient.setProblems(managerToken, contest.getJid(), List.of(
                new ContestProblemData.Builder()
                        .alias("A")
                        .slug(PROBLEM_1_SLUG)
                        .status(ContestProblemStatus.OPEN)
                        .submissionsLimit(0)
                        .build(),
                new ContestProblemData.Builder()
                        .alias("B")
                        .slug(PROBLEM_2_SLUG)
                        .status(ContestProblemStatus.OPEN)
                        .submissionsLimit(1)
                        .build(),
                new ContestProblemData.Builder()
                        .alias("C")
                        .slug(PROBLEM_3_SLUG)
                        .status(ContestProblemStatus.CLOSED)
                        .submissionsLimit(0)
                        .build()));
        return contest;
    }
}

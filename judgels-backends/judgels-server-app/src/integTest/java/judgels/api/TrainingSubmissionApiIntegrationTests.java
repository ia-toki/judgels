package judgels.api;

import static judgels.api.catalog.problem.ProblemType.BUNDLE;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import judgels.api.submission.programming.Grading;
import judgels.api.submission.programming.Submission;
import judgels.api.submission.programming.SubmissionWithSource;
import judgels.api.training.problemset.ProblemSet;
import judgels.api.training.problemset.problem.ProblemSetProblemData;
import judgels.client.TrainingSubmissionClient;
import judgels.grading.api.Verdict;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TrainingSubmissionApiIntegrationTests extends BaseTrainingApiIntegrationTests {
    private final TrainingSubmissionClient submissionClient = createClient(TrainingSubmissionClient.class);

    private ProblemSet problemSet;

    @BeforeEach
    void before() {
        updateProblemStatement(ADMIN, problem1, "Problem 1", "text");

        problemSet = createProblemSet(createArchive("archive"), "problem-set");
        problemSetProblemClient.setProblems(adminToken, problemSet.getJid(), List.of(
                problemSetProblemData("A", PROBLEM_1_SLUG),
                problemSetProblemData("B", PROBLEM_2_SLUG),
                new ProblemSetProblemData.Builder().alias("C").slug(PROBLEM_3_SLUG).type(BUNDLE).build()));
    }

    @Test
    void submit_get_graded_regrade_submission() {
        assertNotFound(() -> submit(USER_A, "bogus", "ac.cpp"));
        assertBadRequest(() -> submit(USER_A, "C", "ac.cpp"))
                .hasMessageContaining("The type of the problem is BUNDLE");
        assertBadRequest(() -> submissionClient.createSubmission(
                userAToken, problemSet.getJid(), "A", "bogus", sourceFile("ac.cpp")))
                .hasMessageContaining("Unknown grading language: 'bogus'");

        Submission submission = submit(USER_A, "A", "wa-40.cpp");
        assertThat(submission.getUserJid()).isEqualTo(userA.getJid());
        assertThat(submission.getProblemJid()).isEqualTo(problem1.getJid());
        assertThat(submission.getContainerJid()).isEqualTo(problemSet.getJid());
        assertThat(submission.getGradingLanguage()).isEqualTo("Cpp11");

        Grading grading = awaitGrading(submission);
        assertThat(grading.getVerdict()).isEqualTo(Verdict.WRONG_ANSWER);
        assertThat(grading.getScore()).isEqualTo(40);

        var response =
                submissionClient.getSubmissionWithSourceById(userBToken, submission.getId());
        assertThat(response.getData().getSubmission().getJid()).isEqualTo(submission.getJid());
        assertThat(response.getData().getSource().get().getSubmissionFiles().get("source").getName())
                .isEqualTo("wa-40.cpp");
        assertThat(response.getProfile().getUsername()).isEqualTo(USER_A);
        assertThat(response.getProblemAlias()).isEqualTo("A");
        assertThat(response.getProblemName()).isEqualTo("Problem 1");
        assertThat(response.getContainerName()).isEqualTo("problem-set");
        assertThat(response.getContainerPath()).containsExactly("problem-set");

        SubmissionWithSource withoutSource =
                submissionClient.getSubmissionWithSourceById(null, submission.getId()).getData();
        assertThat(withoutSource.getSource()).isEmpty();
        assertThat(withoutSource.getReasonNotAllowedToViewSource()).contains("Log in to view submission.");

        submissionClient.regradeSubmission(adminToken, submission.getJid());
        Grading regrading = awaitGrading(submission);
        assertThat(regrading.getJid()).isNotEqualTo(grading.getJid());
        assertThat(regrading.getVerdict()).isEqualTo(Verdict.WRONG_ANSWER);

        submissionClient.regradeSubmissions(adminToken, params(null, null));
        assertThat(awaitGrading(submission).getJid()).isNotEqualTo(regrading.getJid());
    }

    @Test
    void get_submissions() {
        Submission submissionA = submit(USER_A, "A", "ac.cpp");
        Submission submissionB = submit(USER_B, "B", "ac.cpp");

        var response = submissionClient.getSubmissions(userAToken, params(null, null));
        assertThat(response.getData().getPage())
                .extracting(Submission::getJid)
                .containsExactly(submissionB.getJid(), submissionA.getJid());
        assertThat(response.getProfilesMap()).containsOnlyKeys(userA.getJid(), userB.getJid());
        assertThat(response.getProblemAliasesMap()).isEqualTo(Map.of(
                problemSet.getJid() + "-" + problem1.getJid(), "A",
                problemSet.getJid() + "-" + problem2.getJid(), "B"));
        assertThat(response.getConfig().getCanManage()).isFalse();
        assertThat(submissionClient.getSubmissions(adminToken, params(null, null)).getConfig().getCanManage())
                .isTrue();

        assertThat(submissionClient.getSubmissions(userAToken, params(USER_A, null)).getData().getPage())
                .extracting(Submission::getJid)
                .containsExactly(submissionA.getJid());
        assertThat(submissionClient.getSubmissions(userAToken, params(null, "B")).getData().getPage())
                .extracting(Submission::getJid)
                .containsExactly(submissionB.getJid());

        assertNotFound(() -> submissionClient.getSubmissions(userAToken, params("bogus", null)));
        assertNotFound(() -> submissionClient.getSubmissions(userAToken, params(null, "bogus")));
    }

    @Test
    void get_submissions__in_all_containers() {
        Submission submission = submit(USER_A, "A", "ac.cpp");

        var response = submissionClient.getSubmissions(userAToken, new TrainingSubmissionClient.GetSubmissionsParams());
        assertThat(response.getData().getPage())
                .extracting(Submission::getJid)
                .containsExactly(submission.getJid());
        assertThat(response.getProblemNamesMap()).containsEntry(problem1.getJid(), "Problem 1");
        assertThat(response.getContainerNamesMap()).isEqualTo(Map.of(problemSet.getJid(), "problem-set"));
        assertThat(response.getContainerPathsMap()).isEqualTo(Map.of(problemSet.getJid(), List.of("problem-set")));

        var params = new TrainingSubmissionClient.GetSubmissionsParams();
        params.problemAlias = "A";
        assertBadRequest(() -> submissionClient.getSubmissions(userAToken, params))
                .hasMessageContaining("containerJid is required");
        assertBadRequest(() -> submissionClient.regradeSubmissions(adminToken, params))
                .hasMessageContaining("containerJid is required");

        params.problemAlias = null;
        params.problemJid = "bogus";
        assertNotFound(() -> submissionClient.getSubmissions(userAToken, params));

        params.problemJid = null;
        params.containerJid = "bogus";
        assertNotFound(() -> submissionClient.getSubmissions(userAToken, params));
    }

    @Test
    void access() {
        String submissionJid = submit(USER_A, "A", "ac.cpp").getJid();

        assertAccess(token -> submissionClient.getSubmission(token, submissionJid))
                .permitted(ADMIN, USER_A, USER_B, GUEST);
        assertAccess(
                token -> submissionClient.regradeSubmission(token, submissionJid),
                token -> submissionClient.regradeSubmissions(token, params(null, null)))
                .forbidden(USER_A, USER_B)
                .permitted(ADMIN);
    }

    private Submission submit(String username, String problemAlias, String filename) {
        return submissionClient.createSubmission(
                tokenOf(username),
                problemSet.getJid(),
                problemAlias,
                "Cpp11",
                sourceFile(filename));
    }

    private Grading awaitGrading(Submission submission) {
        return awaitResult(
                () -> submissionClient.getSubmission(adminToken, submission.getJid()).getLatestGrading().get(),
                grading -> grading.getVerdict() != Verdict.PENDING);
    }

    private TrainingSubmissionClient.GetSubmissionsParams params(String username, String problemAlias) {
        var params = new TrainingSubmissionClient.GetSubmissionsParams();
        params.containerJid = problemSet.getJid();
        params.username = username;
        params.problemAlias = problemAlias;
        return params;
    }
}

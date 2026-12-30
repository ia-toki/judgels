package judgels.api;

import static judgels.api.catalog.problem.ProblemType.BUNDLE;
import static judgels.api.catalog.problem.ProblemType.PROGRAMMING;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import judgels.api.catalog.problem.ProblemErrors;
import judgels.api.contest.Contest;
import judgels.api.training.problemset.ProblemSet;
import judgels.api.training.problemset.ProblemSetErrors;
import judgels.api.training.problemset.problem.ProblemSetProblem;
import judgels.api.training.problemset.problem.ProblemSetProblemData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Solving the problems is covered in {@link TrainingFlowIntegrationTests}. */
class ProblemSetProblemApiIntegrationTests extends BaseTrainingApiIntegrationTests {
    private ProblemSet problemSet;

    @BeforeEach
    void before() {
        problemSet = createProblemSet(createArchive("archive"), "problem-set");
    }

    @Test
    void set_get_problems() {
        assertThat(getProblems(problemSet)).isEmpty();

        Contest contest1 = createContest(CONTEST_1_SLUG);
        Contest contest2 = createContest(CONTEST_2_SLUG);
        problemSetProblemClient.setProblems(adminToken, problemSet.getJid(), List.of(
                new ProblemSetProblemData.Builder()
                        .from(problemSetProblemData("A", PROBLEM_1_SLUG))
                        .contestSlugs(List.of(CONTEST_1_SLUG, CONTEST_2_SLUG))
                        .build(),
                problemSetProblemData("B", PROBLEM_2_SLUG)));

        ProblemSetProblem problemA = new ProblemSetProblem.Builder()
                .alias("A")
                .problemJid(problem1.getJid())
                .type(PROGRAMMING)
                .contestJids(List.of(contest1.getJid(), contest2.getJid()))
                .build();
        ProblemSetProblem problemB = new ProblemSetProblem.Builder()
                .alias("B")
                .problemJid(problem2.getJid())
                .type(PROGRAMMING)
                .build();
        assertThat(getProblems(problemSet)).containsExactly(problemA, problemB);
        assertThat(problemSetProblemClient.getProblem(userToken, problemSet.getJid(), "A")).isEqualTo(problemA);
        assertNotFound(() -> problemSetProblemClient.getProblem(userToken, problemSet.getJid(), "C"));

        problemSetProblemClient.setProblems(adminToken, problemSet.getJid(), List.of(
                problemSetProblemData("B", PROBLEM_2_SLUG)));
        assertThat(getProblems(problemSet)).containsExactly(problemB);

        assertThat(getProblems(createProblemSet(createArchive("another-archive"), "another-problem-set"))).isEmpty();
    }

    @Test
    void set_problems__unknown_slugs() {
        problemSetProblemClient.setProblems(adminToken, problemSet.getJid(), List.of(
                problemSetProblemData("A", PROBLEM_1_SLUG)));
        List<ProblemSetProblem> problems = getProblems(problemSet);

        assertBadRequest(() -> problemSetProblemClient.setProblems(adminToken, problemSet.getJid(), List.of(
                problemSetProblemData("A", PROBLEM_2_SLUG),
                problemSetProblemData("B", "bogus-2"),
                problemSetProblemData("C", "bogus-1"))))
                .hasFieldOrPropertyWithValue("type", ProblemSetErrors.PROBLEM_SLUGS_NOT_ALLOWED)
                .hasMessageContaining("bogus-1, bogus-2");
        assertThat(getProblems(problemSet)).isEqualTo(problems);
    }

    @Test
    void set_problems__bad_request() throws Exception {
        problemSetProblemClient.setProblems(adminToken, problemSet.getJid(), List.of(
                problemSetProblemData("A", PROBLEM_1_SLUG)));
        List<ProblemSetProblem> problems = getProblems(problemSet);

        for (String alias : List.of("", "A B", "A".repeat(21))) {
            assertBadRequest(() -> problemSetProblemClient.setProblems(adminToken, problemSet.getJid(), List.of(
                    problemSetProblemData(alias, PROBLEM_1_SLUG))))
                    .hasMessageContaining("Invalid alias: '" + alias + "'");
        }

        var response = putJson(adminToken, "/api/v2/problemsets/" + problemSet.getJid() + "/problems", "[null]");
        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.body()).contains("Field '[0]' cannot be null.").doesNotContain("send an empty string");

        assertThat(getProblems(problemSet)).isEqualTo(problems);
    }

    @Test
    void set_problems__type() {
        ProblemSetProblemData problemWithoutType =
                new ProblemSetProblemData.Builder().alias("A").slug(PROBLEM_3_SLUG).build();
        ProblemSetProblem bundleProblem =
                new ProblemSetProblem.Builder().alias("A").problemJid(problem3.getJid()).type(BUNDLE).build();

        problemSetProblemClient.setProblems(adminToken, problemSet.getJid(), List.of(problemWithoutType));
        assertThat(getProblems(problemSet)).containsExactly(bundleProblem);

        assertBadRequest(() -> problemSetProblemClient.setProblems(adminToken, problemSet.getJid(), List.of(
                problemSetProblemData("B", PROBLEM_3_SLUG))))
                .hasFieldOrPropertyWithValue("type", ProblemErrors.TYPES_MISMATCHED)
                .hasMessageContaining(PROBLEM_3_SLUG);
        assertThat(getProblems(problemSet)).containsExactly(bundleProblem);

        executeSql("UPDATE jerahmeel_problem_set_problem SET type = 'PROGRAMMING'");
        problemSetProblemClient.setProblems(adminToken, problemSet.getJid(), List.of(problemWithoutType));
        assertThat(getProblems(problemSet)).containsExactly(bundleProblem);
    }

    @Test
    void set_problems__unknown_contest() {
        assertBadRequest(() -> problemSetProblemClient.setProblems(adminToken, problemSet.getJid(), List.of(
                new ProblemSetProblemData.Builder()
                        .from(problemSetProblemData("A", PROBLEM_1_SLUG))
                        .addContestSlugs("bogus")
                        .build())))
                .hasFieldOrPropertyWithValue("type", ProblemSetErrors.CONTEST_SLUGS_NOT_ALLOWED);
    }

    @Test
    void get_problem_editorial__without_editorial() {
        problemSetProblemClient.setProblems(adminToken, problemSet.getJid(), List.of(
                problemSetProblemData("A", PROBLEM_1_SLUG)));

        assertNotFound(() -> problemSetProblemClient.getProblemEditorial(userToken, problemSet.getJid(), "A"));
    }

    @Test
    void access() {
        assertAccess(token -> problemSetProblemClient.setProblems(token, problemSet.getJid(), List.of()))
                .forbidden(USER)
                .permitted(ADMIN);
    }

    private List<ProblemSetProblem> getProblems(ProblemSet problemSet) {
        return problemSetProblemClient.getProblems(userToken, problemSet.getJid()).getData();
    }
}

package judgels.api;

import static judgels.api.catalog.problem.ProblemType.BUNDLE;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import judgels.api.training.problem.ProblemSetProblemInfo;
import judgels.api.training.problemset.ProblemSet;
import judgels.api.training.problemset.problem.ProblemSetProblemData;
import judgels.client.TrainingProblemClient;
import org.junit.jupiter.api.Test;

class TrainingProblemApiIntegrationTests extends BaseTrainingApiIntegrationTests {
    private final TrainingProblemClient problemClient = createClient(TrainingProblemClient.class);

    @Test
    void get_problems() {
        ProblemSet problemSet = createProblemSet(createArchive("archive"), "problem-set");
        problemSetProblemClient.setProblems(adminToken, problemSet.getJid(), List.of(
                problemSetProblemData("A", PROBLEM_1_SLUG),
                problemSetProblemData("B", PROBLEM_2_SLUG),
                new ProblemSetProblemData.Builder().alias("C").slug(PROBLEM_3_SLUG).type(BUNDLE).build()));

        var response = problemClient.getProblems(userToken);

        assertThat(response.getData().getPage()).containsExactlyInAnyOrder(
                new ProblemSetProblemInfo.Builder()
                        .problemSetSlug("problem-set")
                        .problemAlias("A")
                        .problemJid(problem1.getJid())
                        .build(),
                new ProblemSetProblemInfo.Builder()
                        .problemSetSlug("problem-set")
                        .problemAlias("B")
                        .problemJid(problem2.getJid())
                        .build());
        assertThat(response.getProblemsMap()).containsOnlyKeys(problem1.getJid(), problem2.getJid());
        assertThat(response.getProblemsMap().get(problem1.getJid()).getSlug()).contains(PROBLEM_1_SLUG);
    }
}

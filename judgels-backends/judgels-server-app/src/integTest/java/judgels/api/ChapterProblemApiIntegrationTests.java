package judgels.api;

import static judgels.api.catalog.problem.ProblemType.BUNDLE;
import static judgels.api.catalog.problem.ProblemType.PROGRAMMING;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import judgels.api.training.chapter.Chapter;
import judgels.api.training.chapter.problem.ChapterProblem;
import judgels.api.training.chapter.problem.ChapterProblemData;
import org.junit.jupiter.api.Test;

/** Solving the problems is covered in {@link TrainingFlowIntegrationTests}. */
class ChapterProblemApiIntegrationTests extends BaseTrainingApiIntegrationTests {
    @Test
    void set_get_problems() {
        Chapter chapter = createChapter("chapter");
        assertThat(getProblems(chapter)).isEmpty();

        chapterProblemClient.setProblems(adminToken, chapter.getJid(), List.of(
                chapterProblemData("A", PROBLEM_1_SLUG),
                chapterProblemData("B", PROBLEM_2_SLUG)));
        assertThat(getProblems(chapter)).containsExactly(
                new ChapterProblem.Builder().alias("A").problemJid(problem1.getJid()).type(PROGRAMMING).build(),
                new ChapterProblem.Builder().alias("B").problemJid(problem2.getJid()).type(PROGRAMMING).build());

        chapterProblemClient.setProblems(adminToken, chapter.getJid(), List.of(
                new ChapterProblemData.Builder().alias("A").slug(PROBLEM_3_SLUG).type(BUNDLE).build()));
        assertThat(getProblems(chapter)).containsExactly(
                new ChapterProblem.Builder().alias("A").problemJid(problem3.getJid()).type(BUNDLE).build());

        assertThat(getProblems(createChapter("another-chapter"))).isEmpty();
    }

    @Test
    void access() {
        Chapter chapter = createChapter("chapter");

        assertAccess(token -> chapterProblemClient.setProblems(token, chapter.getJid(), List.of()))
                .forbidden(USER)
                .permitted(ADMIN);
    }

    private List<ChapterProblem> getProblems(Chapter chapter) {
        return chapterProblemClient.getProblems(userToken, chapter.getJid()).getData();
    }
}

package judgels.api;

import static judgels.api.catalog.problem.ProblemType.BUNDLE;
import static judgels.api.catalog.problem.ProblemType.PROGRAMMING;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import judgels.api.catalog.problem.ProblemErrors;
import judgels.api.training.chapter.Chapter;
import judgels.api.training.chapter.problem.ChapterProblem;
import judgels.api.training.chapter.problem.ChapterProblemData;
import judgels.training.chapter.ChapterErrors;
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
    void set_problems__problem_in_another_chapter() {
        Chapter chapterA = createChapter("chapter-a");
        Chapter chapterB = createChapter("chapter-b");
        chapterProblemClient.setProblems(
                adminToken, chapterA.getJid(), List.of(chapterProblemData("A", PROBLEM_1_SLUG)));
        chapterProblemClient.setProblems(
                adminToken, chapterB.getJid(), List.of(chapterProblemData("B", PROBLEM_2_SLUG)));
        List<ChapterProblem> problemsA = getProblems(chapterA);
        List<ChapterProblem> problemsB = getProblems(chapterB);

        assertBadRequest(() -> chapterProblemClient.setProblems(adminToken, chapterB.getJid(), List.of(
                chapterProblemData("X", PROBLEM_1_SLUG),
                chapterProblemData("Y", PROBLEM_2_SLUG))))
                .hasFieldOrPropertyWithValue("type", ChapterErrors.PROBLEM_SLUGS_ALREADY_USED)
                .hasMessageContaining(PROBLEM_1_SLUG);
        assertThat(getProblems(chapterA)).isEqualTo(problemsA);
        assertThat(getProblems(chapterB)).isEqualTo(problemsB);
    }

    @Test
    void set_problems__unknown_slugs() {
        Chapter chapter = createChapter("chapter");
        chapterProblemClient.setProblems(
                adminToken, chapter.getJid(), List.of(chapterProblemData("A", PROBLEM_1_SLUG)));
        List<ChapterProblem> problems = getProblems(chapter);

        assertBadRequest(() -> chapterProblemClient.setProblems(adminToken, chapter.getJid(), List.of(
                chapterProblemData("A", PROBLEM_2_SLUG),
                chapterProblemData("B", "bogus-2"),
                chapterProblemData("C", "bogus-1"))))
                .hasFieldOrPropertyWithValue("type", ChapterErrors.PROBLEM_SLUGS_NOT_ALLOWED)
                .hasMessageContaining("bogus-1, bogus-2");
        assertBadRequest(() -> chapterProblemClient.setProblems(
                adminToken, chapter.getJid(), List.of(chapterProblemData("", PROBLEM_1_SLUG))))
                .hasMessageContaining("Invalid alias: ''");
        assertThat(getProblems(chapter)).isEqualTo(problems);
    }

    @Test
    void set_problems__type() {
        Chapter chapter = createChapter("chapter");
        ChapterProblemData problemWithoutType =
                new ChapterProblemData.Builder().alias("A").slug(PROBLEM_3_SLUG).build();
        ChapterProblem bundleProblem =
                new ChapterProblem.Builder().alias("A").problemJid(problem3.getJid()).type(BUNDLE).build();

        chapterProblemClient.setProblems(adminToken, chapter.getJid(), List.of(problemWithoutType));
        assertThat(getProblems(chapter)).containsExactly(bundleProblem);

        assertBadRequest(() -> chapterProblemClient.setProblems(adminToken, chapter.getJid(), List.of(
                chapterProblemData("B", PROBLEM_3_SLUG))))
                .hasFieldOrPropertyWithValue("type", ProblemErrors.TYPES_MISMATCHED)
                .hasMessageContaining(PROBLEM_3_SLUG);
        assertThat(getProblems(chapter)).containsExactly(bundleProblem);

        executeSql("UPDATE jerahmeel_chapter_problem SET type = 'PROGRAMMING'");
        chapterProblemClient.setProblems(adminToken, chapter.getJid(), List.of(problemWithoutType));
        assertThat(getProblems(chapter)).containsExactly(bundleProblem);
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

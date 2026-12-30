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
    void set_problems__without_type() {
        Chapter chapter = createChapter("chapter");
        ChapterProblemData problemWithoutType =
                new ChapterProblemData.Builder().alias("A").slug(PROBLEM_3_SLUG).build();
        ChapterProblem bundleProblem =
                new ChapterProblem.Builder().alias("A").problemJid(problem3.getJid()).type(BUNDLE).build();

        chapterProblemClient.setProblems(adminToken, chapter.getJid(), List.of(problemWithoutType));
        assertThat(getProblems(chapter)).containsExactly(bundleProblem);

        executeSql("UPDATE jerahmeel_chapter_problem SET type = 'PROGRAMMING'");
        chapterProblemClient.setProblems(adminToken, chapter.getJid(), List.of(problemWithoutType));
        assertThat(getProblems(chapter)).containsExactly(bundleProblem);
    }

    @Test
    void set_problems__bad_request() {
        Chapter chapter = createChapter("chapter");
        Chapter anotherChapter = createChapter("another-chapter");
        chapterProblemClient.setProblems(
                adminToken, chapter.getJid(), List.of(chapterProblemData("A", PROBLEM_1_SLUG)));
        chapterProblemClient.setProblems(
                adminToken, anotherChapter.getJid(), List.of(chapterProblemData("B", PROBLEM_2_SLUG)));
        List<ChapterProblem> problems = getProblems(chapter);
        List<ChapterProblem> anotherProblems = getProblems(anotherChapter);

        assertBadRequest(() -> chapterProblemClient.setProblems(adminToken, chapter.getJid(), List.of(
                chapterProblemData("A", PROBLEM_3_SLUG),
                chapterProblemData("B", "bogus-2"),
                chapterProblemData("C", "bogus-1"))))
                .hasFieldOrPropertyWithValue("type", ChapterErrors.PROBLEM_SLUGS_NOT_ALLOWED)
                .hasMessageContaining("bogus-1, bogus-2");

        assertBadRequest(() -> chapterProblemClient.setProblems(adminToken, chapter.getJid(), List.of(
                chapterProblemData("X", PROBLEM_1_SLUG),
                chapterProblemData("Y", PROBLEM_2_SLUG))))
                .hasFieldOrPropertyWithValue("type", ChapterErrors.PROBLEM_SLUGS_ALREADY_USED)
                .hasMessageContaining(PROBLEM_2_SLUG);

        assertBadRequest(() -> chapterProblemClient.setProblems(adminToken, chapter.getJid(), List.of(
                chapterProblemData("B", PROBLEM_3_SLUG))))
                .hasFieldOrPropertyWithValue("type", ProblemErrors.TYPES_MISMATCHED)
                .hasMessageContaining(PROBLEM_3_SLUG);

        assertBadRequest(() -> chapterProblemClient.setProblems(
                adminToken, chapter.getJid(), List.of(chapterProblemData("", PROBLEM_1_SLUG))))
                .hasMessageContaining("Invalid alias: ''");

        assertThat(getProblems(chapter)).isEqualTo(problems);
        assertThat(getProblems(anotherChapter)).isEqualTo(anotherProblems);
    }

    @Test
    void set_problems__access() {
        Chapter chapter = createChapter("chapter");

        assertAccess(token -> chapterProblemClient.setProblems(token, chapter.getJid(), List.of()))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);
    }

    private List<ChapterProblem> getProblems(Chapter chapter) {
        return chapterProblemClient.getProblems(userToken, chapter.getJid()).getData();
    }
}

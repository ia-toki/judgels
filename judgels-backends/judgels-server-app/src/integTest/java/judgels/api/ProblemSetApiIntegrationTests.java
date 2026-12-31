package judgels.api;

import static judgels.api.training.problemset.ProblemSetErrors.ARCHIVE_SLUG_NOT_FOUND;
import static judgels.api.training.problemset.ProblemSetErrors.SLUG_ALREADY_EXISTS;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import judgels.api.contest.Contest;
import judgels.api.training.archive.Archive;
import judgels.api.training.problemset.ProblemSet;
import judgels.api.training.problemset.ProblemSetCreateData;
import judgels.api.training.problemset.ProblemSetUpdateData;
import judgels.api.training.problemset.problem.ProblemSetProblemData;
import judgels.client.ProblemSetClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ProblemSetApiIntegrationTests extends BaseTrainingApiIntegrationTests {
    private Archive archiveA;
    private Archive archiveB;

    @BeforeEach
    void before() {
        archiveA = createArchive("archive-a");
        archiveB = createArchive("archive-b");
    }

    @Test
    void create_update_get_problem_set() {
        ProblemSet problemSet = problemSetClient.createProblemSet(adminToken, new ProblemSetCreateData.Builder()
                .slug("problem-set-a")
                .name("Problem Set A")
                .archiveSlug("archive-a")
                .description("Written by [user:userB]")
                .contestTime(Instant.ofEpochSecond(1))
                .build());
        assertThat(problemSet.getSlug()).isEqualTo("problem-set-a");
        assertThat(problemSet.getName()).isEqualTo("Problem Set A");
        assertThat(problemSet.getArchiveJid()).isEqualTo(archiveA.getJid());
        assertThat(problemSet.getDescription()).isEqualTo("Written by [user:userB]");
        assertThat(problemSet.getContestTime()).isEqualTo(Instant.ofEpochSecond(1));
        assertThat(problemSetClient.getProblemSetBySlug(userToken, "problem-set-a")).isEqualTo(problemSet);

        assertThat(problemSetClient.getProblemSets(userToken, null).getProfilesMap()).containsKey(userB.getJid());

        problemSet = problemSetClient.updateProblemSet(
                adminToken,
                problemSet.getJid(),
                new ProblemSetUpdateData.Builder()
                        .slug("problem-set-new")
                        .name("New Problem Set")
                        .archiveSlug("archive-b")
                        .description("This is a new problem set")
                        .contestTime(Instant.ofEpochSecond(2))
                        .build());
        assertThat(problemSet.getSlug()).isEqualTo("problem-set-new");
        assertThat(problemSet.getName()).isEqualTo("New Problem Set");
        assertThat(problemSet.getArchiveJid()).isEqualTo(archiveB.getJid());
        assertThat(problemSet.getDescription()).isEqualTo("This is a new problem set");
        assertThat(problemSet.getContestTime()).isEqualTo(Instant.ofEpochSecond(2));
        assertThat(problemSetClient.getProblemSetBySlug(userToken, "problem-set-new")).isEqualTo(problemSet);
        assertNotFound(() -> problemSetClient.getProblemSetBySlug(userToken, "problem-set-a"))
                .hasMessageContaining("Problem set 'problem-set-a' not found.");
    }

    @Test
    void get_problem_sets() {
        ProblemSet problemSet1 = createProblemSet(archiveA, "Problem Set 1", 1);
        ProblemSet problemSet2A = createProblemSet(archiveA, "Problem Set 2A", 2);
        ProblemSet problemSet2B = createProblemSet(archiveB, "Problem Set 2B", 2);
        ProblemSet problemSet9 = createProblemSet(archiveB, "Problem Set 9", 9);
        ProblemSet problemSet10 = createProblemSet(archiveB, "Problem Set 10", 10);
        ProblemSet problemSet0 = createProblemSet(archiveB, "Problem Set 0", 0);

        assertThat(getProblemSets(null, null)).containsExactly(
                problemSet0, problemSet10, problemSet9, problemSet2B, problemSet2A, problemSet1);
        assertThat(getProblemSets("archive-a", null)).containsExactly(problemSet2A, problemSet1);
        assertThat(getProblemSets("archive-b", null)).containsExactly(
                problemSet10, problemSet9, problemSet2B, problemSet0);
        assertThat(getProblemSets(null, "Set 2")).containsExactly(problemSet2B, problemSet2A);
    }

    @Test
    void get_problem_sets__with_term_filter() {
        ProblemSet problemSet1 = createProblemSet(archiveA, "osn-2025", "National Olympiad", 1);
        ProblemSet problemSet2 = createProblemSet(archiveB, "final-round", "Final of osn", 2);
        createProblemSet(archiveA, "weekly", "Weekly Contest", 3);

        assertThat(getProblemSets(null, "osn")).containsExactly(problemSet2, problemSet1);
        assertThat(getProblemSets(null, "Olympiad")).containsExactly(problemSet1);
        assertThat(getProblemSets("archive-b", "osn")).containsExactly(problemSet2);
        assertThat(getProblemSets(null, "bogus")).isEmpty();
    }

    @Test
    void search_problem_set() {
        Contest contest = createContest(CONTEST_1_SLUG);
        ProblemSet problemSet = createProblemSetFromContest(CONTEST_1_SLUG);

        assertThat(problemSetClient.searchProblemSet(contest.getJid())).isEqualTo(problemSet);
    }

    @Test
    void create_update_problem_set__bad_request() {
        ProblemSet problemSetA = createProblemSet(archiveA, "problem-set-a");
        ProblemSet problemSetB = createProblemSet(archiveA, "problem-set-b");

        assertBadRequest(() -> createProblemSet(archiveA, "problem-set-a"))
                .hasFieldOrPropertyWithValue("type", SLUG_ALREADY_EXISTS)
                .hasMessageContaining("Problem set slug 'problem-set-a' already exists.");
        assertBadRequest(() -> problemSetClient.updateProblemSet(
                adminToken,
                problemSetB.getJid(),
                new ProblemSetUpdateData.Builder().slug("problem-set-a").build()))
                .hasFieldOrPropertyWithValue("type", SLUG_ALREADY_EXISTS)
                .hasMessageContaining("Problem set slug 'problem-set-a' already exists.");

        assertBadRequest(() -> problemSetClient.createProblemSet(adminToken, new ProblemSetCreateData.Builder()
                .slug("problem-set-c")
                .name("Problem Set C")
                .archiveSlug("bogus")
                .build()))
                .hasFieldOrPropertyWithValue("type", ARCHIVE_SLUG_NOT_FOUND)
                .hasMessageContaining("Archive slug 'bogus' not found.");
        assertBadRequest(() -> problemSetClient.updateProblemSet(
                adminToken,
                problemSetB.getJid(),
                new ProblemSetUpdateData.Builder().archiveSlug("bogus").build()))
                .hasFieldOrPropertyWithValue("type", ARCHIVE_SLUG_NOT_FOUND)
                .hasMessageContaining("Archive slug 'bogus' not found.");

        assertThat(getProblemSets(null, null)).containsExactlyInAnyOrder(problemSetA, problemSetB);
    }

    @Test
    void get_problem_sets__not_found() {
        assertNotFound(() -> getProblemSets("bogus", null)).hasMessageContaining("Archive 'bogus' not found.");
    }

    @Test
    void get_problem_set_stats__not_found() {
        assertNotFound(() -> problemSetClient.getProblemSetStats(userToken, "bogus"))
                .hasMessageContaining("Problem set 'bogus' not found.");
    }

    @Test
    void search_problem_set__not_found() {
        createContest(CONTEST_1_SLUG);
        createProblemSetFromContest(CONTEST_1_SLUG);
        Contest otherContest = createContest(CONTEST_2_SLUG);

        assertNotFound(() -> problemSetClient.searchProblemSet(otherContest.getJid()))
                .hasMessageContaining("Problem set of contest '" + otherContest.getJid() + "' not found.");
        assertNotFound(() -> problemSetClient.searchProblemSet("bogus"))
                .hasMessageContaining("Problem set of contest 'bogus' not found.");
    }

    @Test
    void create_update_problem_set__access() {
        ProblemSet problemSet = createProblemSet(archiveA, "problem-set");

        assertAccess(
                token -> problemSetClient.createProblemSet(token, new ProblemSetCreateData.Builder()
                        .slug(randomString())
                        .name("Problem Set")
                        .archiveSlug("archive-a")
                        .build()),
                token -> problemSetClient.updateProblemSet(
                        token,
                        problemSet.getJid(),
                        new ProblemSetUpdateData.Builder().build()))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);
    }

    private ProblemSet createProblemSet(Archive archive, String name, long contestTime) {
        return createProblemSet(archive, name.toLowerCase().replace(' ', '-'), name, contestTime);
    }

    private ProblemSet createProblemSet(Archive archive, String slug, String name, long contestTime) {
        return problemSetClient.createProblemSet(adminToken, new ProblemSetCreateData.Builder()
                .slug(slug)
                .name(name)
                .archiveSlug(archive.getSlug())
                .contestTime(Instant.ofEpochSecond(contestTime))
                .build());
    }

    private ProblemSet createProblemSetFromContest(String contestSlug) {
        ProblemSet problemSet = createProblemSet(archiveA, "problem-set");
        problemSetProblemClient.setProblems(adminToken, problemSet.getJid(), List.of(
                new ProblemSetProblemData.Builder()
                        .from(problemSetProblemData("A", PROBLEM_1_SLUG))
                        .addContestSlugs(contestSlug)
                        .build()));
        return problemSet;
    }

    private List<ProblemSet> getProblemSets(String archiveSlug, String term) {
        var params = new ProblemSetClient.GetProblemSetsParams();
        params.archiveSlug = archiveSlug;
        params.term = term;
        return problemSetClient.getProblemSets(userToken, params).getData().getPage();
    }
}

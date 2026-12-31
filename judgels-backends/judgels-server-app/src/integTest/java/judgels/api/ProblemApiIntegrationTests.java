package judgels.api;

import static judgels.api.catalog.problem.ProblemErrors.SLUG_ALREADY_EXISTS;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import judgels.api.catalog.problem.Problem;
import judgels.api.catalog.problem.ProblemCreateData;
import judgels.api.catalog.problem.ProblemType;
import judgels.api.catalog.problem.ProblemUpdateData;
import judgels.api.user.User;
import judgels.client.ProblemClient;
import judgels.client.ProblemClient.GetProblemsParams;
import judgels.client.ProblemTagClient;
import judgels.client.UserRoleClient;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ProblemApiIntegrationTests extends BaseCatalogApiIntegrationTests {
    private static final String AUTHOR = "author";
    private static final String WRITER = "writer";

    private final ProblemClient problemClient = createClient(ProblemClient.class);
    private final ProblemTagClient tagClient = createClient(ProblemTagClient.class);
    private final UserRoleClient roleClient = createClient(UserRoleClient.class);

    private static User author;

    @BeforeAll
    static void beforeAll() {
        author = createUser(AUTHOR);
        User writer = createUser(WRITER);
        for (User user : List.of(author, writer)) {
            getToken(user);
            grantProblemWriter(user);
        }
    }

    @Test
    void create_update_get_problem() {
        Problem problem = problemClient.createProblem(adminToken, new ProblemCreateData.Builder()
                .slug("problem-a")
                .gradingEngine("Batch")
                .additionalNote("This is problem A")
                .initialLanguage("en-US")
                .build());
        assertThat(problem.getSlug()).isEqualTo("problem-a");
        assertThat(problem.getAdditionalNote()).isEqualTo("This is problem A");
        assertThat(problem.getType()).isEqualTo(ProblemType.PROGRAMMING);
        assertThat(problem.getAuthorJid()).isEqualTo(admin.getJid());
        assertThat(problemClient.getProblem(adminToken, problem.getJid())).isEqualTo(problem);

        assertThat(createBundleProblem(ADMIN, "problem-b").getType()).isEqualTo(ProblemType.BUNDLE);

        problem = problemClient.updateProblem(adminToken, problem.getJid(), new ProblemUpdateData.Builder()
                .slug("problem-new")
                .additionalNote("This is a new problem")
                .build());
        assertThat(problem.getSlug()).isEqualTo("problem-new");
        assertThat(problem.getAdditionalNote()).isEqualTo("This is a new problem");
        assertThat(problemClient.getProblem(adminToken, problem.getJid())).isEqualTo(problem);
        assertThat(problemClient.getProblemBySlug(adminToken, "problem-new")).isEqualTo(problem);
        assertNotFound(() -> problemClient.getProblemBySlug(adminToken, "problem-a"))
                .hasMessageContaining("Problem 'problem-a' not found.");

        problem = problemClient.updateProblem(adminToken, problem.getJid(), new ProblemUpdateData.Builder()
                .slug("problem-newer")
                .build());
        assertThat(problem.getSlug()).isEqualTo("problem-newer");
        assertThat(problem.getAdditionalNote()).isEqualTo("This is a new problem");

        problem = problemClient.updateProblem(adminToken, problem.getJid(), new ProblemUpdateData.Builder()
                .additionalNote("")
                .build());
        assertThat(problem.getSlug()).isEqualTo("problem-newer");
        assertThat(problem.getAdditionalNote()).isEmpty();
    }

    @Test
    void create_update_problem__bad_request() {
        createProblem(ADMIN, "problem-a");
        Problem problem = createProblem(ADMIN, "problem-b");

        assertBadRequest(() -> createProblem(ADMIN, "problem-a"))
                .hasFieldOrPropertyWithValue("type", SLUG_ALREADY_EXISTS)
                .hasMessageContaining("Problem slug 'problem-a' already exists.");
        assertBadRequest(() -> problemClient.updateProblem(adminToken, problem.getJid(), updateData("problem-a")))
                .hasFieldOrPropertyWithValue("type", SLUG_ALREADY_EXISTS)
                .hasMessageContaining("Problem slug 'problem-a' already exists.");
        assertBadRequest(() -> createProblem(ADMIN, "problem-c", "bogus"))
                .hasMessageContaining("Unknown grading engine: 'bogus'. Allowed: Batch, ")
                .hasMessageContaining(", Bundle.");
        assertBadRequest(() -> problemClient.createProblem(adminToken, new ProblemCreateData.Builder()
                .slug("problem-c")
                .gradingEngine("Batch")
                .additionalNote("")
                .initialLanguage("bogus")
                .build()))
                .hasMessageContaining("Unknown language: 'bogus'.");

        assertThat(problemClient.getProblems(adminToken, new GetProblemsParams()).getData().getPage())
                .extracting(Problem::getSlug)
                .containsExactly("problem-b", "problem-a");
    }

    @Test
    void get_problems() {
        Problem adminProblem = createProblem(ADMIN, "problem-a");
        Problem authorProblem = createProblem(AUTHOR, "problem-b");
        tagClient.setTopicTags(adminToken, adminProblem.getJid(), Set.of("topic-graph"));

        var response = problemClient.getProblems(adminToken, new GetProblemsParams());
        assertThat(response.getData().getPage())
                .extracting(Problem::getJid)
                .containsExactly(authorProblem.getJid(), adminProblem.getJid());
        assertThat(response.getProfilesMap()).containsOnlyKeys(admin.getJid(), author.getJid());

        var params = new GetProblemsParams();
        params.term = "problem-a";
        assertThat(problemClient.getProblems(adminToken, params).getData().getPage())
                .extracting(Problem::getJid)
                .containsExactly(adminProblem.getJid());

        params = new GetProblemsParams();
        params.tags = Set.of("topic-graph");
        assertThat(problemClient.getProblems(adminToken, params).getData().getPage())
                .extracting(Problem::getJid)
                .containsExactly(adminProblem.getJid());

        response = problemClient.getProblems(tokenOf(AUTHOR), new GetProblemsParams());
        assertThat(response.getData().getPage()).extracting(Problem::getJid).containsExactly(authorProblem.getJid());
        assertThat(response.getProfilesMap()).containsOnlyKeys(author.getJid());
    }

    @Test
    void create_get_problems__access() {
        assertAccess(
                token -> problemClient.createProblem(token, createData(randomString())),
                token -> problemClient.getProblems(token, new GetProblemsParams()))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN, WRITER);
    }

    @Test
    void update_get_problem__access() {
        Problem problem = createProblem(AUTHOR, "problem");
        assertThat(problem.getAuthorJid()).isNotEqualTo(admin.getJid());

        assertAccess(
                token -> problemClient.getProblem(token, problem.getJid()),
                token -> problemClient.getProblemPermissions(token, problem.getJid()),
                token -> problemClient.updateProblem(token, problem.getJid(), updateData("problem")))
                .unauthorized(GUEST)
                .forbidden(USER, WRITER)
                .permitted(ADMIN, AUTHOR);

        assertAccess(token -> problemClient.getProblemBySlug(token, "problem"))
                .unauthorized(GUEST)
                .notFound(USER, WRITER)
                .permitted(ADMIN, AUTHOR);

        assertThat(problemClient.getProblemPermissions(adminToken, problem.getJid()).getCanManage()).isTrue();
        assertThat(problemClient.getProblemPermissions(tokenOf(AUTHOR), problem.getJid()).getCanManage()).isTrue();

        User formerWriter = createUser("former_writer");
        String formerWriterToken = getToken(formerWriter);
        grantProblemWriter(formerWriter);
        Problem formerWriterProblem = createProblem("former_writer", "other-problem");
        roleClient.setRoles(adminToken, formerWriter.getJid(), Set.of());
        assertForbidden(() -> problemClient.getProblem(formerWriterToken, formerWriterProblem.getJid()));
    }

    private static ProblemCreateData createData(String slug) {
        return new ProblemCreateData.Builder()
                .slug(slug)
                .gradingEngine("Batch")
                .additionalNote("")
                .initialLanguage("en-US")
                .build();
    }

    private static ProblemUpdateData updateData(String slug) {
        return new ProblemUpdateData.Builder().slug(slug).additionalNote("").build();
    }
}

package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import judgels.api.catalog.problem.tag.ProblemTagCategory;
import judgels.api.catalog.problem.tag.ProblemTagOption;
import judgels.api.user.User;
import judgels.client.ProblemTagClient;
import org.junit.jupiter.api.Test;

class ProblemTagApiIntegrationTests extends BaseCatalogApiIntegrationTests {
    private final ProblemTagClient tagClient = createClient(ProblemTagClient.class);

    @Test
    void set_get_tags() {
        String problemJid = createProblem(ADMIN, "problem").getJid();
        assertThat(tagClient.getTopicTags(adminToken, problemJid)).isEmpty();

        tagClient.setTopicTags(adminToken, problemJid, Set.of("topic-ad hoc", "topic-graph"));
        tagClient.setTopicTags(adminToken, problemJid, Set.of("topic-graph", "topic-graph: shortest path"));
        assertThat(tagClient.getTopicTags(adminToken, problemJid))
                .containsExactlyInAnyOrder("topic-graph", "topic-graph: shortest path");

        executeSql("INSERT INTO sandalphon_problem_tag (problemJid, tag, createdAt) VALUES (?, 'topic-old', NOW())", problemJid);
        tagClient.setTopicTags(adminToken, problemJid, Set.of("topic-graph", "topic-old"));
        tagClient.setTopicTags(adminToken, problemJid, Set.of("topic-graph", "topic-graph: shortest path"));

        List<ProblemTagCategory> categories = tagClient.getAllTags(adminToken).getData();
        assertThat(categories)
                .extracting(ProblemTagCategory::getTitle)
                .containsExactly("Visibility", "Statement", "Editorial", "Tag");
        assertThat(categories.get(0).getOptions()).containsExactly(
                new ProblemTagOption.Builder().label("private").value("visibility-private").count(1).build(),
                new ProblemTagOption.Builder().label("public").value("visibility-public").count(0).build());
        assertThat(categories.get(3).getOptions()).containsExactly(
                new ProblemTagOption.Builder().label("graph").value("topic-graph").count(1).build(),
                new ProblemTagOption.Builder()
                        .label("graph: shortest path")
                        .value("topic-graph: shortest path")
                        .count(1)
                        .build());

        assertThat(tagClient.getAllTopicTags(adminToken))
                .contains("topic-ad hoc", "topic-graph", "topic-graph: shortest path");

        User writer = createUser("writer");
        grantProblemWriter(writer);
        String writerToken = getToken(writer);

        categories = tagClient.getAllTags(writerToken).getData();
        assertThat(categories)
                .extracting(ProblemTagCategory::getTitle)
                .containsExactly("Visibility", "Statement", "Editorial");
        assertThat(categories.get(0).getOptions()).allMatch(option -> option.getCount() == 0);
        assertThat(tagClient.getAllTopicTags(writerToken)).contains("topic-ad hoc");
    }

    @Test
    void set_tags__bad_request() {
        String problemJid = createProblem(ADMIN, "problem").getJid();
        tagClient.setTopicTags(adminToken, problemJid, Set.of("topic-graph"));

        assertBadRequest(() -> tagClient.setTopicTags(
                adminToken, problemJid, Set.of("topic-graph", "topic-bogus", "visibility-public")))
                .hasMessageContaining("Unknown topic tags: topic-bogus, visibility-public");
        assertThat(tagClient.getTopicTags(adminToken, problemJid)).containsExactly("topic-graph");
    }

    @Test
    void set_get_tags__access() {
        String problemJid = createProblem(ADMIN, "problem").getJid();

        assertAccess(
                token -> tagClient.getTopicTags(token, problemJid),
                token -> tagClient.setTopicTags(token, problemJid, Set.of()),
                token -> tagClient.getAllTags(token))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);
    }
}

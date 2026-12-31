package judgels.catalog.problem.tag;

import static com.google.common.base.Preconditions.checkArgument;
import static jakarta.ws.rs.core.HttpHeaders.AUTHORIZATION;
import static jakarta.ws.rs.core.MediaType.APPLICATION_JSON;
import static judgels.core.JudgelsRequestChecks.checkAllowed;
import static judgels.core.JudgelsRequestChecks.checkFound;

import com.google.common.collect.Sets;
import io.dropwizard.hibernate.UnitOfWork;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import judgels.api.catalog.problem.Problem;
import judgels.api.catalog.problem.tag.ProblemTagCategory;
import judgels.api.catalog.problem.tag.ProblemTagOption;
import judgels.api.catalog.problem.tag.ProblemTagsResponse;
import judgels.catalog.problem.ProblemRoleChecker;
import judgels.catalog.problem.ProblemStore;
import judgels.core.api.AuthHeader;
import judgels.session.ActorChecker;

@Path("/api/v4/problems")
public class ProblemTagResource {
    @Inject protected ActorChecker actorChecker;
    @Inject protected ProblemRoleChecker roleChecker;
    @Inject protected ProblemStore problemStore;
    @Inject protected ProblemTagStore tagStore;

    @Inject public ProblemTagResource() {}

    @GET
    @Path("/tags")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ProblemTagsResponse getAllTags(@HeaderParam(AUTHORIZATION) AuthHeader authHeader) {
        String actorJid = actorChecker.check(authHeader);
        checkAllowed(roleChecker.isWriter(actorJid));

        Map<String, Integer> tagCounts = tagStore.getTagCounts(roleChecker.isAdmin(actorJid));

        List<ProblemTagOption> topicOptions = ProblemTags.TOPIC_TAGS.stream()
                .filter(tagCounts::containsKey)
                .map(tag -> createOption(tag.substring("topic-".length()), tag, tagCounts))
                .collect(Collectors.toList());

        ProblemTagsResponse.Builder response = new ProblemTagsResponse.Builder()
                .addData(new ProblemTagCategory.Builder()
                        .title("Visibility")
                        .addOptions(createOption("private", "visibility-private", tagCounts))
                        .addOptions(createOption("public", "visibility-public", tagCounts))
                        .build())
                .addData(new ProblemTagCategory.Builder()
                        .title("Statement")
                        .addOptions(createOption("has English statement", "statement-en", tagCounts))
                        .build())
                .addData(new ProblemTagCategory.Builder()
                        .title("Editorial")
                        .addOptions(createOption("has no editorial", "editorial-no", tagCounts))
                        .addOptions(createOption("has editorial", "editorial-yes", tagCounts))
                        .addOptions(createOption("has English editorial", "editorial-en", tagCounts))
                        .build());

        if (!topicOptions.isEmpty()) {
            response.addData(new ProblemTagCategory.Builder()
                    .title("Tag")
                    .options(topicOptions)
                    .build());
        }

        return response.build();
    }

    @GET
    @Path("/topic-tags")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public List<String> getAllTopicTags(@HeaderParam(AUTHORIZATION) AuthHeader authHeader) {
        actorChecker.check(authHeader);

        return ProblemTags.TOPIC_TAGS;
    }

    @GET
    @Path("/{problemJid}/topic-tags")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public Set<String> getTopicTags(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("problemJid") String problemJid) {

        String actorJid = actorChecker.check(authHeader);
        Problem problem = checkFound("Problem", problemJid, problemStore.getProblemByJid(problemJid));
        checkAllowed(roleChecker.canView(actorJid, problem));

        return tagStore.findTopicTags(problemJid);
    }

    @PUT
    @Path("/{problemJid}/topic-tags")
    @Consumes(APPLICATION_JSON)
    @UnitOfWork
    public void setTopicTags(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("problemJid") String problemJid,
            Set<String> topicTags) {

        String actorJid = actorChecker.check(authHeader);
        Problem problem = checkFound("Problem", problemJid, problemStore.getProblemByJid(problemJid));
        checkAllowed(roleChecker.canEdit(actorJid, problem));

        Set<String> knownTags = Sets.union(Set.copyOf(ProblemTags.TOPIC_TAGS), tagStore.findTopicTags(problemJid));
        Set<String> unknownTags = Sets.difference(topicTags, knownTags);
        checkArgument(unknownTags.isEmpty(), "Unknown topic tags: %s", String.join(", ", new TreeSet<>(unknownTags)));

        tagStore.updateTopicTags(problemJid, topicTags);
    }

    private static ProblemTagOption createOption(String name, String value, Map<String, Integer> tagCounts) {
        return new ProblemTagOption.Builder()
                .label(name)
                .value(value)
                .count(tagCounts.getOrDefault(value, 0))
                .build();
    }
}

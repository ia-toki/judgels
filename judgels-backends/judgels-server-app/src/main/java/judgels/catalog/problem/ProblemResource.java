package judgels.catalog.problem;

import static com.google.common.base.Preconditions.checkArgument;
import static jakarta.ws.rs.core.HttpHeaders.AUTHORIZATION;
import static jakarta.ws.rs.core.MediaType.APPLICATION_JSON;
import static judgels.core.JudgelsRequestChecks.checkAllowed;
import static judgels.core.JudgelsRequestChecks.checkFound;
import static judgels.core.JudgelsRequestChecks.checkNotEmpty;

import com.google.common.collect.Lists;
import io.dropwizard.hibernate.UnitOfWork;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import judgels.api.catalog.problem.Problem;
import judgels.api.catalog.problem.ProblemCreateData;
import judgels.api.catalog.problem.ProblemErrors;
import judgels.api.catalog.problem.ProblemPermissions;
import judgels.api.catalog.problem.ProblemUpdateData;
import judgels.api.catalog.problem.ProblemsResponse;
import judgels.catalog.WorldLanguageRegistry;
import judgels.core.api.AuthHeader;
import judgels.grading.engines.GradingEngineRegistry;
import judgels.persistence.api.Page;
import judgels.profile.ProfileStore;
import judgels.session.ActorChecker;

@Path("/api/v4/problems")
public class ProblemResource {
    private static final int PAGE_SIZE = 20;

    @Inject protected ActorChecker actorChecker;
    @Inject protected ProblemRoleChecker roleChecker;
    @Inject protected ProblemStore problemStore;
    @Inject protected ProblemCreator problemCreator;
    @Inject protected ProfileStore profileStore;

    @Inject public ProblemResource() {}

    @GET
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ProblemsResponse getProblems(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @QueryParam("term") @DefaultValue("") String termFilter,
            @QueryParam("tags") Set<String> tagsFilter,
            @QueryParam("page") @DefaultValue("1") int pageNumber) {

        String actorJid = actorChecker.check(authHeader);
        checkAllowed(roleChecker.isWriter(actorJid));

        Optional<String> userJid = roleChecker.isAdmin(actorJid) ? Optional.empty() : Optional.of(actorJid);
        Page<Problem> problems = problemStore.getProblems(userJid, termFilter, tagsFilter, pageNumber, PAGE_SIZE);

        var authorJids = Lists.transform(problems.getPage(), Problem::getAuthorJid);

        return new ProblemsResponse.Builder()
                .data(problems)
                .profilesMap(profileStore.getProfiles(authorJids))
                .build();
    }

    @POST
    @Consumes(APPLICATION_JSON)
    @Produces(APPLICATION_JSON)
    @UnitOfWork
    public Problem createProblem(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            ProblemCreateData data) {

        String actorJid = actorChecker.check(authHeader);
        checkAllowed(roleChecker.isWriter(actorJid));

        checkGradingEngineValid(data.getGradingEngine());
        checkLanguageValid(data.getInitialLanguage());
        if (problemStore.problemExistsBySlug(data.getSlug())) {
            throw ProblemErrors.slugAlreadyExists(data.getSlug());
        }

        return problemCreator.createProblem(
                actorJid,
                data.getSlug(),
                data.getGradingEngine(),
                data.getAdditionalNote(),
                data.getInitialLanguage());
    }

    @GET
    @Path("/{problemJid}")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public Problem getProblem(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("problemJid") String problemJid) {

        String actorJid = actorChecker.check(authHeader);
        Problem problem = checkFound(problemStore.getProblemByJid(problemJid));
        checkAllowed(roleChecker.canView(actorJid, problem));

        return problem;
    }

    @GET
    @Path("/{problemJid}/permissions")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ProblemPermissions getProblemPermissions(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("problemJid") String problemJid) {

        String actorJid = actorChecker.check(authHeader);
        Problem problem = checkFound(problemStore.getProblemByJid(problemJid));
        checkAllowed(roleChecker.canView(actorJid, problem));

        return new ProblemPermissions.Builder()
                .canManage(roleChecker.isAuthorOrAbove(actorJid, problem))
                .reasonNotAllowedToSubmit(roleChecker.canSubmit(actorJid, problem))
                .build();
    }

    @GET
    @Path("/slug/{problemSlug}")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public Problem getProblemBySlug(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("problemSlug") String problemSlug) {

        String actorJid = actorChecker.check(authHeader);
        Problem problem = checkFound(problemStore.getProblemBySlug(problemSlug));
        checkAllowed(roleChecker.canView(actorJid, problem));

        return problem;
    }

    @POST
    @Path("/{problemJid}")
    @Consumes(APPLICATION_JSON)
    @Produces(APPLICATION_JSON)
    @UnitOfWork
    public Problem updateProblem(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("problemJid") String problemJid,
            ProblemUpdateData data) {

        String actorJid = actorChecker.check(authHeader);
        Problem problem = checkFound(problemStore.getProblemByJid(problemJid));
        checkAllowed(roleChecker.canEdit(actorJid, problem));
        checkNotEmpty("slug", data.getSlug());

        if (data.getSlug().isPresent()) {
            String newSlug = data.getSlug().get();
            if (!problem.getSlug().equals(newSlug) && problemStore.problemExistsBySlug(newSlug)) {
                throw ProblemErrors.slugAlreadyExists(newSlug);
            }
        }

        problemStore.updateProblem(problemJid, data);

        return checkFound(problemStore.getProblemByJid(problemJid));
    }

    private static void checkGradingEngineValid(String gradingEngine) {
        Set<String> allowed = new LinkedHashSet<>(GradingEngineRegistry.getInstance().getNamesMap().keySet());
        allowed.add("Bundle");
        checkArgument(allowed.contains(gradingEngine),
                "Unknown grading engine: '%s'. Allowed: %s.", gradingEngine, String.join(", ", allowed));
    }

    private static void checkLanguageValid(String language) {
        Set<String> allowed = WorldLanguageRegistry.getInstance().getLanguages().keySet();
        checkArgument(allowed.contains(language),
                "Unknown language: '%s'. Allowed: %s.", language, String.join(", ", allowed));
    }
}

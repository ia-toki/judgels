package judgels.contest.clarification;

import static com.google.common.base.Preconditions.checkArgument;
import static jakarta.ws.rs.core.HttpHeaders.AUTHORIZATION;
import static jakarta.ws.rs.core.MediaType.APPLICATION_JSON;
import static judgels.core.JudgelsRequestChecks.checkAllowed;
import static judgels.core.JudgelsRequestChecks.checkFound;
import static judgels.core.JudgelsRequestChecks.checkTitleValid;

import com.google.common.collect.ImmutableSet;
import io.dropwizard.hibernate.UnitOfWork;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import judgels.api.contest.Contest;
import judgels.api.contest.clarification.ContestClarification;
import judgels.api.contest.clarification.ContestClarificationAnswerData;
import judgels.api.contest.clarification.ContestClarificationConfig;
import judgels.api.contest.clarification.ContestClarificationData;
import judgels.api.contest.clarification.ContestClarificationStatus;
import judgels.api.contest.clarification.ContestClarificationsResponse;
import judgels.api.profile.Profile;
import judgels.catalog.problem.ProblemService;
import judgels.contest.ContestStore;
import judgels.contest.log.ContestLogger;
import judgels.contest.problem.ContestProblemStore;
import judgels.core.api.AuthHeader;
import judgels.persistence.api.Page;
import judgels.profile.ProfileStore;
import judgels.session.ActorChecker;

@Path("/api/v2/contests/{contestJid}/clarifications")
public class ContestClarificationResource {
    private static final int PAGE_SIZE = 20;

    @Inject protected ActorChecker actorChecker;
    @Inject protected ContestStore contestStore;
    @Inject protected ContestLogger contestLogger;
    @Inject protected ContestClarificationRoleChecker clarificationRoleChecker;
    @Inject protected ContestClarificationStore clarificationStore;
    @Inject protected ContestProblemStore problemStore;
    @Inject protected ProfileStore profileStore;
    @Inject protected ProblemService problemService;

    @Inject public ContestClarificationResource() {}

    @POST
    @Consumes(APPLICATION_JSON)
    @Produces(APPLICATION_JSON)
    @UnitOfWork
    public ContestClarification createClarification(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("contestJid") String contestJid,
            ContestClarificationData data) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(clarificationRoleChecker.canCreate(actorJid, contest));
        checkTitleValid(data.getTitle());

        String topicJid = data.getTopicJid();
        checkArgument(
                topicJid.equals(contestJid) || problemStore.getOpenProblemJids(contestJid).contains(topicJid),
                "Topic '%s' is neither the contest nor one of its open problems.", topicJid);

        ContestClarification clarification = clarificationStore.createClarification(contestJid, data);

        contestLogger.log(contestJid, "CREATE_CLARIFICATION", clarification.getJid(), clarification.getTopicJid());

        return clarification;
    }

    @GET
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ContestClarificationsResponse getClarifications(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("contestJid") String contestJid,
            @QueryParam("status") Optional<ContestClarificationStatus> status,
            @QueryParam("language") Optional<String> language,
            @QueryParam("page") @DefaultValue("1") int pageNumber) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(clarificationRoleChecker.canViewOwn(actorJid, contest));

        boolean canSupervise = clarificationRoleChecker.canSupervise(actorJid, contest);

        Optional<String> userFilter = Optional.empty();
        Optional<ContestClarificationStatus> statusFilter = Optional.empty();

        if (canSupervise) {
            statusFilter = status;
        } else {
            userFilter = Optional.of(actorJid);
        }

        Page<ContestClarification> clarifications = clarificationStore.getClarifications(contestJid, userFilter, statusFilter, pageNumber, PAGE_SIZE);

        List<String> problemJidsSortedByAlias;
        Set<String> problemJids;

        boolean canCreate = clarificationRoleChecker.canCreate(actorJid, contest);
        if (canCreate) {
            problemJidsSortedByAlias = problemStore.getOpenProblemJids(contestJid);
            problemJids = ImmutableSet.copyOf(problemJidsSortedByAlias);
        } else {
            problemJidsSortedByAlias = Collections.emptyList();
            problemJids = clarifications.getPage()
                    .stream()
                    .map(ContestClarification::getTopicJid)
                    .filter(topicJid -> !topicJid.equals(contestJid))
                    .collect(Collectors.toSet());
        }

        boolean canManage = clarificationRoleChecker.canManage(actorJid, contest);
        ContestClarificationConfig config = new ContestClarificationConfig.Builder()
                .canCreate(canCreate)
                .canSupervise(canSupervise)
                .canManage(canManage)
                .problemJids(problemJidsSortedByAlias)
                .build();

        Set<String> userJids = clarifications.getPage()
                .stream()
                .flatMap(c -> Stream.of(Optional.of(c.getUserJid()), c.getAnswererJid()))
                .filter(Optional::isPresent)
                .map(Optional::get)
                .collect(Collectors.toSet());

        Map<String, Profile> profilesMap = profileStore.getProfiles(userJids, contest.getBeginTime());

        Map<String, String> problemAliasesMap = problemStore.getProblemAliasesByJids(contestJid, problemJids);
        Map<String, String> problemNamesMap = problemService.getProblemNames(problemJids, language);

        contestLogger.log(contestJid, "OPEN_CLARIFICATIONS");

        return new ContestClarificationsResponse.Builder()
                .data(clarifications)
                .config(config)
                .profilesMap(profilesMap)
                .problemAliasesMap(problemAliasesMap)
                .problemNamesMap(problemNamesMap)
                .build();
    }

    @PUT
    @Path("/{clarificationJid}/answer")
    @Consumes(APPLICATION_JSON)
    @Produces(APPLICATION_JSON)
    @UnitOfWork
    public ContestClarification answerClarification(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("contestJid") String contestJid,
            @PathParam("clarificationJid") String clarificationJid,
            ContestClarificationAnswerData data) {

        String actorJid = actorChecker.check(authHeader);
        Contest contest = checkFound("Contest", contestJid, contestStore.getContestByJid(contestJid));
        checkAllowed(clarificationRoleChecker.canManage(actorJid, contest));
        checkFound(
                "Clarification", clarificationJid, clarificationStore.getClarification(contestJid, clarificationJid));

        ContestClarification clarification = clarificationStore.answerClarification(
                contestJid,
                clarificationJid,
                data.getAnswer());

        contestLogger.log(contestJid, "ANSWER_CLARIFICATION", clarificationJid, clarification.getTopicJid());

        return clarification;
    }
}

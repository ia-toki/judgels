package judgels.contest.rating;

import static jakarta.ws.rs.core.HttpHeaders.AUTHORIZATION;
import static jakarta.ws.rs.core.MediaType.APPLICATION_JSON;
import static judgels.api.contest.scoreboard.ContestScoreboardType.OFFICIAL;
import static judgels.core.JudgelsRequestChecks.checkAllowed;
import static judgels.core.JudgelsRequestChecks.checkFound;
import static judgels.core.JudgelsRequestChecks.checkRequired;

import com.google.common.collect.Lists;
import io.dropwizard.hibernate.UnitOfWork;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import judgels.api.contest.Contest;
import judgels.api.contest.ContestInfo;
import judgels.api.contest.module.DivisionModuleConfig;
import judgels.api.contest.rating.ContestRating;
import judgels.api.contest.rating.ContestRatingChanges;
import judgels.api.contest.rating.ContestRatingHistoryResponse;
import judgels.api.contest.rating.ContestsPendingRatingResponse;
import judgels.api.contest.scoreboard.Scoreboard;
import judgels.api.contest.scoreboard.ScoreboardEntry;
import judgels.api.profile.Profile;
import judgels.api.user.rating.RatingEvent;
import judgels.api.user.rating.UserRating;
import judgels.api.user.rating.UserRatingEvent;
import judgels.contest.ContestRoleChecker;
import judgels.contest.ContestStore;
import judgels.contest.module.ContestModuleStore;
import judgels.contest.scoreboard.ContestScoreboardBuilder;
import judgels.contest.scoreboard.ContestScoreboardStore;
import judgels.contest.scoreboard.RawContestScoreboard;
import judgels.core.api.AuthHeader;
import judgels.profile.ProfileStore;
import judgels.session.ActorChecker;
import judgels.user.UserStore;
import judgels.user.rating.UserRatingStore;

@Path("/api/v2/contest-rating")
public class ContestRatingResource {
    @Inject protected ActorChecker actorChecker;
    @Inject protected ContestRoleChecker contestRoleChecker;
    @Inject protected ContestStore contestStore;
    @Inject protected ContestModuleStore moduleStore;
    @Inject protected ContestScoreboardStore scoreboardStore;
    @Inject protected ContestScoreboardBuilder scoreboardBuilder;
    @Inject protected ContestRatingProvider ratingProvider;
    @Inject protected ProfileStore profileStore;
    @Inject protected UserStore userStore;
    @Inject protected UserRatingStore userRatingStore;

    @Inject public ContestRatingResource() {}

    @GET
    @Path("/history")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ContestRatingHistoryResponse getRatingHistory(@QueryParam("username") String username) {
        checkRequired("username", username);
        String userJid = checkFound("User", username, userStore.translateUsernameToJid(username));

        List<UserRatingEvent> userRatingEvents = userRatingStore.getUserRatingEvents(userJid);

        var contestJids = Lists.transform(userRatingEvents, UserRatingEvent::getEventJid);
        Map<String, ContestInfo> contestInfosMap = contestStore.getContestInfosByJids(contestJids);

        List<ContestRating> data = userRatingEvents.stream()
                .map(e -> new ContestRating.Builder()
                        .contestJid(e.getEventJid())
                        .rating(e.getRating())
                        .build())
                .collect(Collectors.toList());

        return new ContestRatingHistoryResponse.Builder()
                .data(data)
                .contestsMap(contestInfosMap)
                .build();
    }

    @GET
    @Path("/pending")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ContestsPendingRatingResponse getContestsPendingRating(@HeaderParam(AUTHORIZATION) AuthHeader authHeader) {
        String actorJid = actorChecker.check(authHeader);
        checkAllowed(contestRoleChecker.canAdminister(actorJid));

        Optional<RatingEvent> latestEvent = userRatingStore.getLatestRatingEvent();
        Instant latestTime = latestEvent.isPresent() ? latestEvent.get().getTime() : Instant.EPOCH;

        List<Contest> contests = contestStore.getPublicContestsAfter(latestTime);
        Map<String, ContestRatingChanges> ratingChangesMap = contests.stream()
                .collect(Collectors.toMap(Contest::getJid, this::getRatingChanges));

        return new ContestsPendingRatingResponse.Builder()
                .data(contests)
                .ratingChangesMap(ratingChangesMap)
                .build();
    }

    private ContestRatingChanges getRatingChanges(Contest contest) {
        Optional<RawContestScoreboard> raw = scoreboardStore.getScoreboard(contest.getJid(), OFFICIAL);
        if (!raw.isPresent()) {
            return new ContestRatingChanges.Builder().build();
        }

        Scoreboard scoreboard = scoreboardBuilder.buildScoreboard(raw.get(), contest, "", true, true);

        Map<String, Integer> ranksMap = scoreboard.getContent().getEntries().stream()
                .filter(ScoreboardEntry::hasSubmission)
                .collect(Collectors.toMap(ScoreboardEntry::getContestantJid, ScoreboardEntry::getRank));

        Map<String, Profile> profilesMap = profileStore.getProfiles(ranksMap.keySet(), contest.getBeginTime());

        // If the contest allows higher divisions to participate unofficially, only contestants in
        // the contest's own division are rated; the higher-division participants are left untouched.
        Optional<DivisionModuleConfig> divisionConfig = moduleStore.getDivisionModuleConfig(contest.getJid());
        boolean officialDivisionOnly =
                divisionConfig.isPresent() && divisionConfig.get().getAllowHigherDivisionsUnofficially();

        List<String> contestantJids = Lists.newArrayList();
        Map<String, UserRating> currentRatingsMap = new HashMap<>();

        for (Map.Entry<String, Profile> entry : profilesMap.entrySet()) {
            String contestantJid = entry.getKey();
            Optional<UserRating> rating = entry.getValue().getRating();

            if (officialDivisionOnly && !ratingProvider.isRatingInDivision(rating, divisionConfig.get().getDivision())) {
                continue;
            }

            contestantJids.add(contestantJid);
            if (rating.isPresent()) {
                currentRatingsMap.put(contestantJid, rating.get());
            }
        }

        Map<String, UserRating> ratingsMap = ratingProvider.getUpdatedRatings(contestantJids, ranksMap, currentRatingsMap);

        return new ContestRatingChanges.Builder()
                .ratingsMap(ratingsMap)
                .profilesMap(profilesMap)
                .build();
    }
}

package judgels.contest.scoreboard;

import java.time.Instant;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import judgels.api.contest.contestant.ContestContestant;
import judgels.api.profile.Profile;

public abstract class BaseScoreboardProcessorTests {
    protected static final String CONTEST_JID = "JIDC";

    private final ScoreboardProcessor scoreboardProcessor;

    protected BaseScoreboardProcessorTests(ScoreboardProcessor scoreboardProcessor) {
        this.scoreboardProcessor = scoreboardProcessor;
    }

    protected ScoreboardProcessResult process(ScoreboardProcessParams.Builder params) {
        return scoreboardProcessor.process(params.build());
    }

    protected static Map<String, Set<ContestContestant>> contestants(ContestContestant... contestants) {
        return Map.of(CONTEST_JID, Set.of(contestants));
    }

    protected static ContestContestant contestant(String userJid) {
        return new ContestContestant.Builder().userJid(userJid).build();
    }

    protected static ContestContestant contestant(String userJid, Instant contestStartTime) {
        return new ContestContestant.Builder().userJid(userJid).contestStartTime(contestStartTime).build();
    }

    protected static Map<String, Profile> profiles(String... userJids) {
        return Arrays.stream(userJids).collect(Collectors.toMap(
                Function.identity(),
                userJid -> new Profile.Builder().username(userJid).build()));
    }
}

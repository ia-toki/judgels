package judgels.contest.scoreboard.bundle;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import judgels.api.contest.module.BundleStyleModuleConfig;
import judgels.api.contest.scoreboard.BundleScoreboard.BundleScoreboardEntry;
import judgels.api.contest.scoreboard.ScoreboardState;
import judgels.api.submission.bundle.Grading;
import judgels.api.submission.bundle.ItemSubmission;
import judgels.api.submission.bundle.ItemVerdict;
import judgels.contest.scoreboard.BaseScoreboardProcessorTests;
import judgels.contest.scoreboard.ScoreboardProcessParams;
import judgels.contest.scoreboard.ScoreboardProcessResult;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class BundleScoreboardProcessorTests extends BaseScoreboardProcessorTests {
    BundleScoreboardProcessorTests() {
        super(new BundleScoreboardProcessor());
    }

    @Test
    void latest_answered_time_calculation() {
        List<ItemSubmission> submissions = List.of(
                createItemSubmission("JIDS-1", "JIDITEM-1", 300, "c1", "p2", ItemVerdict.ACCEPTED, 4),
                createItemSubmission("JIDS-5", "JIDITEM-1", 501, "c2", "p1", ItemVerdict.WRONG_ANSWER, -1),
                createItemSubmission("JIDS-3", "JIDITEM-2", 500, "c1", "p2", ItemVerdict.ACCEPTED, 4),
                createItemSubmission("JIDS-4", "JIDITEM-2", 600, "c1", "p1", ItemVerdict.WRONG_ANSWER, -1));

        ScoreboardProcessResult result = process(params().bundleItemSubmissions(submissions));

        assertThat(result.getEntries()).containsExactly(
                entry(1, "c1")
                        .scores(List.of(-1, 8))
                        .totalScores(7)
                        .lastAnsweredTime(Instant.ofEpochSecond(600))
                        .build(),
                entry(2, "c2")
                        .scores(List.of(-1, 0))
                        .totalScores(-1)
                        .lastAnsweredTime(Instant.ofEpochSecond(501))
                        .build());
    }

    @Nested
    class Sorting {
        @Test
        void total_scores_over_last_answered_time() {
            List<ItemSubmission> submissions = List.of(
                    createItemSubmission("JIDS-1", "JIDITEM-1", 300, "c1", "p1", ItemVerdict.ACCEPTED, 4),
                    createItemSubmission("JIDS-5", "JIDITEM-1", 400, "c2", "p1", ItemVerdict.WRONG_ANSWER, -1),
                    createItemSubmission("JIDS-3", "JIDITEM-2", 100, "c1", "p2", ItemVerdict.ACCEPTED, 4));

            ScoreboardProcessResult result = process(params().bundleItemSubmissions(submissions));

            assertThat(result.getEntries()).containsExactly(
                    entry(1, "c1")
                            .scores(List.of(4, 4))
                            .totalScores(8)
                            .lastAnsweredTime(Instant.ofEpochSecond(300))
                            .build(),
                    entry(2, "c2")
                            .scores(List.of(-1, 0))
                            .totalScores(-1)
                            .lastAnsweredTime(Instant.ofEpochSecond(400))
                            .build());
        }

        @Test
        void last_answered_time_as_tiebreaker() {
            List<ItemSubmission> submissions = List.of(
                    createItemSubmission("JIDS-1", "JIDITEM-1", 300, "c1", "p1", ItemVerdict.ACCEPTED, 4),
                    createItemSubmission("JIDS-5", "JIDITEM-1", 400, "c2", "p1", ItemVerdict.WRONG_ANSWER, 4));

            ScoreboardProcessResult result = process(params().bundleItemSubmissions(submissions));

            assertThat(result.getEntries()).containsExactly(
                    entry(1, "c2")
                            .scores(List.of(4, 0))
                            .totalScores(4)
                            .lastAnsweredTime(Instant.ofEpochSecond(400))
                            .build(),
                    entry(1, "c1")
                            .scores(List.of(4, 0))
                            .totalScores(4)
                            .lastAnsweredTime(Instant.ofEpochSecond(300))
                            .build());
        }
    }

    private static ItemSubmission createItemSubmission(
            String jid,
            String itemJid,
            int time,
            String userJid,
            String problemJid,
            ItemVerdict verdict,
            int score) {

        return new ItemSubmission.Builder()
                .containerJid(CONTEST_JID)
                .jid(jid)
                .itemJid(itemJid)
                .answer("answer")
                .time(Instant.ofEpochSecond(time))
                .userJid(userJid)
                .problemJid(problemJid)
                .grading(new Grading.Builder().verdict(verdict).score(score).build())
                .build();
    }

    private static ScoreboardProcessParams.Builder params() {
        return new ScoreboardProcessParams.Builder()
                .scoreboardState(new ScoreboardState.Builder()
                        .addProblemJids("p1", "p2")
                        .addProblemAliases("A", "B")
                        .build())
                .styleModuleConfig(new BundleStyleModuleConfig.Builder().build())
                .contestContestantsMap(contestants(contestant("c1"), contestant("c2")))
                .putContestBeginTimesMap(CONTEST_JID, Instant.ofEpochSecond(60))
                .profilesMap(profiles("c1", "c2", "c3"));
    }

    private static BundleScoreboardEntry.Builder entry(int rank, String contestantJid) {
        return new BundleScoreboardEntry.Builder()
                .rank(rank)
                .contestantJid(contestantJid);
    }
}

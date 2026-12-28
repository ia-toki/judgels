package judgels.contest.scoreboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.MockitoAnnotations.initMocks;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import judgels.api.contest.Contest;
import judgels.api.contest.ContestStyle;
import judgels.api.contest.module.IoiStyleModuleConfig;
import judgels.api.contest.module.ScoreboardModuleConfig;
import judgels.api.contest.scoreboard.ContestScoreboardType;
import judgels.api.contest.scoreboard.IoiScoreboard;
import judgels.api.contest.scoreboard.IoiScoreboard.IoiScoreboardContent;
import judgels.api.contest.scoreboard.IoiScoreboard.IoiScoreboardEntry;
import judgels.api.contest.scoreboard.Scoreboard;
import judgels.api.contest.scoreboard.ScoreboardState;
import judgels.contest.module.ContestModuleStore;
import judgels.contest.problem.ContestProblemStore;
import judgels.grading.api.LanguageRestriction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;

class ContestScoreboardBuilderTests {
    private static final String CONTEST_JID = "contestJid";
    private static final String USER_JID = "userJid";

    private ScoreboardProcessorRegistry processorRegistry;
    @Mock private ContestModuleStore moduleStore;
    @Mock private ContestProblemStore problemStore;
    @Mock private ObjectMapper mapper;

    private ContestScoreboardBuilder scoreboardBuilder;

    private Contest contest;
    private RawContestScoreboard raw;

    @BeforeEach
    void before() {
        initMocks(this);

        processorRegistry = new ScoreboardProcessorRegistry();

        scoreboardBuilder = new ContestScoreboardBuilder(processorRegistry, moduleStore, problemStore, mapper);

        contest = new Contest.Builder()
                .id(1)
                .jid(CONTEST_JID)
                .slug("slug")
                .style(ContestStyle.IOI)
                .name("name")
                .beginTime(Instant.MIN)
                .duration(Duration.ZERO)
                .build();

        when(moduleStore.getScoreboardModuleConfig(CONTEST_JID)).thenReturn(
                new ScoreboardModuleConfig.Builder()
                        .isIncognitoScoreboard(false)
                        .build());

        raw = new RawContestScoreboard.Builder()
                .scoreboard("json")
                .type(ContestScoreboardType.OFFICIAL)
                .updatedTime(Instant.ofEpochMilli(42))
                .build();
    }

    @Test
    void paginate_scoreboard() {
        List<IoiScoreboardEntry> entries = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            IoiScoreboardEntry entry = mock(IoiScoreboardEntry.class);
            when(entry.getRank()).thenReturn(i);
            entries.add(entry);
        }

        IoiScoreboard scoreboard = new IoiScoreboard.Builder()
                .state(new ScoreboardState.Builder().build())
                .content(new IoiScoreboardContent.Builder().entries(entries).build())
                .build();

        Scoreboard page1 = scoreboardBuilder.paginateScoreboard(scoreboard, contest, 1, 3);
        assertThat(page1.getContent().getEntries()).hasSize(3);
        assertThat(page1.getContent().getEntries().get(0).getRank()).isEqualTo(0);
        assertThat(page1.getContent().getEntries().get(1).getRank()).isEqualTo(1);
        assertThat(page1.getContent().getEntries().get(2).getRank()).isEqualTo(2);

        Scoreboard page2 = scoreboardBuilder.paginateScoreboard(scoreboard, contest, 2, 3);
        assertThat(page2.getContent().getEntries()).hasSize(2);
        assertThat(page2.getContent().getEntries().get(0).getRank()).isEqualTo(3);
        assertThat(page2.getContent().getEntries().get(1).getRank()).isEqualTo(4);
    }

    @Test
    void build_scoreboard_when_incognito() throws IOException {
        mockScoreboardWithTwoContestants();

        when(moduleStore.getScoreboardModuleConfig(CONTEST_JID)).thenReturn(
                new ScoreboardModuleConfig.Builder()
                        .isIncognitoScoreboard(true)
                        .build());

        Scoreboard incognitoScoreboard = scoreboardBuilder.buildScoreboard(raw, contest, USER_JID, false, true);
        assertThat(incognitoScoreboard.getContent().getEntries()).hasSize(1);
        assertThat(incognitoScoreboard.getContent().getEntries().get(0).getRank()).isEqualTo(-1);
        assertThat(incognitoScoreboard.getContent().getEntries().get(0).getContestantJid()).isEqualTo(USER_JID);

        incognitoScoreboard = scoreboardBuilder.buildScoreboard(raw, contest, USER_JID, true, true);
        assertThat(incognitoScoreboard.getContent().getEntries()).hasSize(2);
    }

    @Test
    void build_scoreboard_when_not_incognito() throws IOException {
        mockScoreboardWithTwoContestants();

        Scoreboard scoreboard = scoreboardBuilder.buildScoreboard(raw, contest, USER_JID, false, true);
        assertThat(scoreboard.getContent().getEntries()).hasSize(2);
    }

    @Test
    void build_scoreboard_when_problems_are_filtered() throws IOException {
        IoiStyleModuleConfig config = new IoiStyleModuleConfig.Builder()
                .gradingLanguageRestriction(LanguageRestriction.noRestriction())
                .build();
        when(moduleStore.getIoiStyleModuleConfig(CONTEST_JID)).thenReturn(config);

        IoiScoreboard scoreboard = new IoiScoreboard.Builder()
                .state(new ScoreboardState.Builder()
                        .addProblemJids("p1", "p2", "p3")
                        .addProblemAliases("A", "B", "C")
                        .build())
                .content(new IoiScoreboardContent.Builder().addEntries(
                        new IoiScoreboardEntry.Builder()
                                .rank(1)
                                .contestantJid("jid1")
                                .contestantUsername("jid1")
                                .contestantRating(0)
                                .addScores(Optional.of(6), Optional.of(8), Optional.empty())
                                .totalScores(14)
                                .lastAffectingPenalty(0)
                                .build(),
                        new IoiScoreboardEntry.Builder()
                                .rank(2)
                                .contestantJid("jid2")
                                .contestantUsername("jid2")
                                .contestantRating(0)
                                .addScores(Optional.of(1), Optional.of(2), Optional.of(7))
                                .totalScores(10)
                                .lastAffectingPenalty(0)
                                .build()).build())
                .build();
        when(mapper.readValue(anyString(), eq(IoiScoreboard.class))).thenReturn(scoreboard);

        when(problemStore.getOpenProblemJids(CONTEST_JID)).thenReturn(List.of("p1", "p3"));

        Scoreboard filteredScoreboard = scoreboardBuilder.buildScoreboard(raw, contest, USER_JID, false, false);
        assertThat(filteredScoreboard).isEqualTo(new IoiScoreboard.Builder()
                .state(new ScoreboardState.Builder()
                        .addProblemJids("p1", "p3")
                        .addProblemAliases("A", "C")
                        .build())
                .content(new IoiScoreboardContent.Builder().addEntries(
                        new IoiScoreboardEntry.Builder()
                                .rank(1)
                                .contestantJid("jid2")
                                .contestantUsername("jid2")
                                .contestantRating(0)
                                .addScores(Optional.of(1), Optional.of(7))
                                .totalScores(8)
                                .lastAffectingPenalty(0)
                                .build(),
                        new IoiScoreboardEntry.Builder()
                                .rank(2)
                                .contestantJid("jid1")
                                .contestantUsername("jid1")
                                .contestantRating(0)
                                .addScores(Optional.of(6), Optional.empty())
                                .totalScores(6)
                                .lastAffectingPenalty(0)
                                .build()).build())
                .build());
    }

    private void mockScoreboardWithTwoContestants() throws IOException {
        IoiScoreboard scoreboard = new IoiScoreboard.Builder()
                .state(new ScoreboardState.Builder().build())
                .content(new IoiScoreboardContent.Builder()
                        .addEntries(
                                mockEntry(1, "random-jid", "random-username"),
                                mockEntry(2, USER_JID, "username"))
                        .build())
                .build();
        when(mapper.readValue(anyString(), eq(IoiScoreboard.class))).thenReturn(scoreboard);
    }

    private static IoiScoreboardEntry mockEntry(int rank, String contestantJid, String contestantUsername) {
        IoiScoreboardEntry entry = mock(IoiScoreboardEntry.class);
        when(entry.getRank()).thenReturn(rank);
        when(entry.getContestantJid()).thenReturn(contestantJid);
        when(entry.getContestantUsername()).thenReturn(contestantUsername);
        when(entry.getContestantRating()).thenReturn(0);
        return entry;
    }
}

package org.domi.furnace.server.scores;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import org.domi.furnace.api.text.Text;
import org.junit.jupiter.api.Test;

/** 플러그인 점수판(Paper CraftScoreboardManager): 기준 점수는 플러그인 점수판에도 오르고, 플레이어별 점수판은 퇴장하면 풀린다. */
class PlayerScoreboardsTest {

    @Test
    void criteriaUpdatesReachPluginBoards() {
        PlayerScoreboards boards = new PlayerScoreboards(List::of);
        ServerScoreboard main = new ServerScoreboard(boards::mainViewers, null);
        boards.main(main);
        ServerScoreboard plugin = boards.newBoard();
        assertEquals(List.of(main, plugin), boards.all());

        PlayerTeam red = main.addPlayerTeam("red");
        red.color(ChatFormatting.RED);
        main.addPlayerToTeam("Victim", red);
        ObjectiveCriteria crit = ObjectiveCriteria.TEAM_KILL[ChatFormatting.RED.id()];
        Objective onMain = main.addObjective("k", crit, Text.text("k"), ObjectiveCriteria.RenderType.INTEGER, true, null);
        Objective onPlugin = plugin.addObjective("k", crit, Text.text("k"), ObjectiveCriteria.RenderType.INTEGER, true, null);

        main.handleTeamKill(ScoreHolder.forNameOnly("Killer"), "Victim", ObjectiveCriteria.TEAM_KILL);
        assertEquals(1, main.getPlayerScoreInfo(ScoreHolder.forNameOnly("Killer"), onMain).value());
        assertEquals(1, plugin.getPlayerScoreInfo(ScoreHolder.forNameOnly("Killer"), onPlugin).value(), "Paper forAllObjectives: 플러그인 점수판도");
    }

    @Test
    void playerBoardFallsBackToMain() {
        PlayerScoreboards boards = new PlayerScoreboards(List::of);
        ServerScoreboard main = new ServerScoreboard(boards::mainViewers, null);
        boards.main(main);
        UUID id = UUID.randomUUID();
        assertSame(main, boards.boardOf(id));
        boards.playerLeft(id);
        assertSame(main, boards.boardOf(id));
        assertTrue(boards.mainViewers().isEmpty());
    }

    @Test
    void bulkTeamChanges() {
        ServerScoreboard b = new ServerScoreboard(List::of, null);
        PlayerTeam t = b.addPlayerTeam("t");
        assertTrue(b.addPlayersToTeam(List.of("a", "b"), t));
        assertEquals(List.of("a", "b"), t.playersCopy().stream().sorted().toList());
        b.removePlayersFromTeam(List.of("a", "b"), t);
        assertNull(b.getPlayersTeam("a"));
        assertEquals(false, b.addPlayersToTeam(List.of(), t), "아무도 안 들어가면 거짓(Paper)");
    }
}

// 공개 API Scoreboards·Team: 주 점수판 팀 만들기·고치기·항목 옮기기(/team 과 같은 점수판), 플레이어별 점수판 보여 주기·되돌리기.
package org.domi.furnace.test;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.domi.furnace.api.scoreboard.TeamOption;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Text;
import org.junit.jupiter.api.Test;

class ScoreboardTeamsApiTest {

    @Test
    void teamsLiveOnTheMainBoardAndBoardsCanBeShownPerPlayer() {
        try (var server = FurnaceTestServer.start()) {
            var boards = server.api().scoreboards();
            var main = boards.main();
            var red = main.createTeam("red");
            assertThrows(IllegalArgumentException.class, () -> main.createTeam("red"));
            assertEquals(red, main.team("red"));
            assertEquals(red, main.teamOrCreate("red"));

            red.prefix(Text.text("[R] "));
            red.color(NamedTextColor.RED);
            red.friendlyFire(false);
            red.nameTagVisibility(TeamOption.OTHER_TEAMS);
            red.collisionRule(TeamOption.NEVER);
            assertEquals(Text.text("[R] "), red.prefix());
            assertEquals(NamedTextColor.RED, red.color());
            assertFalse(red.friendlyFire());
            assertEquals(TeamOption.OTHER_TEAMS, red.nameTagVisibility());
            assertEquals(TeamOption.NEVER, red.collisionRule());
            red.color(null);
            assertNull(red.color());

            assertTrue(red.addEntry("Alex"));
            assertFalse(red.addEntry("Alex"));
            var blue = main.createTeam("blue");
            assertTrue(blue.addEntry("Alex"), "다른 팀이면 옮긴다");
            assertEquals(blue, main.teamOf("Alex"));
            assertEquals(List.of(), red.entries());
            assertFalse(red.removeEntry("Alex"));
            assertTrue(blue.removeEntry("Alex"));
            assertNull(main.teamOf("Alex"));

            // /team 명령도 같은 점수판을 본다
            server.execute("team add green");
            assertNotNull(main.team("green"));
            main.removeTeam(red);
            assertNull(main.team("red"));

            var tp = server.join("Viewer");
            server.tick(2);
            tp.sync();
            assertEquals(main, boards.viewedBy(tp.player()));
            var mine = boards.create();
            mine.createTeam("only-mine");
            boards.show(tp.player(), mine);
            assertEquals(mine, boards.viewedBy(tp.player()));
            assertNull(main.team("only-mine"), "새 점수판은 주 점수판과 따로다");
            boards.show(tp.player(), main);
            assertEquals(main, boards.viewedBy(tp.player()));
        }
    }
}

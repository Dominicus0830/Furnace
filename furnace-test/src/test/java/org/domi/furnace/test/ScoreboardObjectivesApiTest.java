// 공개 API Objective: 목표 만들기·점수 쓰기·더하기·지우기·목록, 자리 걸기, 읽기 전용 기준, /scoreboard 와 같은 점수판.
package org.domi.furnace.test;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import java.util.OptionalInt;
import org.domi.furnace.api.scoreboard.DisplaySlot;
import org.domi.furnace.api.text.Text;
import org.junit.jupiter.api.Test;

class ScoreboardObjectivesApiTest {

    @Test
    void objectivesAndScoresShareTheVanillaBoard() {
        try (var server = FurnaceTestServer.start()) {
            var main = server.api().scoreboards().main();
            var kills = main.createObjective("kills", "dummy", Text.text("Kills"));
            assertThrows(IllegalArgumentException.class, () -> main.createObjective("kills", "dummy", Text.text("x")));
            assertThrows(IllegalArgumentException.class, () -> main.createObjective("bad", "no_such_criteria", Text.text("x")));
            assertEquals(kills, main.objective("kills"));
            assertEquals("dummy", kills.criteria());

            assertEquals(OptionalInt.empty(), kills.score("Alex"));
            kills.setScore("Alex", 3);
            assertEquals(5, kills.addScore("Alex", 2));
            assertEquals(1, kills.addScore("Sam", 1));
            assertEquals(OptionalInt.of(5), kills.score("Alex"));
            assertEquals(Map.of("Alex", 5, "Sam", 1), kills.scores());
            kills.resetScore("Sam");
            assertEquals(OptionalInt.empty(), kills.score("Sam"));

            // /scoreboard 명령과 같은 점수판
            server.execute("scoreboard players add Alex kills 10");
            assertEquals(OptionalInt.of(15), kills.score("Alex"));

            main.display(DisplaySlot.SIDEBAR, kills);
            assertEquals(kills, main.displayed(DisplaySlot.SIDEBAR));
            main.display("sidebar.team.red", kills);
            assertThrows(IllegalArgumentException.class, () -> main.display("nowhere", kills));
            main.display(DisplaySlot.SIDEBAR, null);
            assertNull(main.displayed(DisplaySlot.SIDEBAR));

            var health = main.createObjective("hp", "health", Text.text("HP"));
            assertThrows(IllegalStateException.class, () -> health.setScore("Alex", 1), "읽기 전용 기준");
            main.removeObjective(kills);
            assertNull(main.objective("kills"));
        }
    }
}

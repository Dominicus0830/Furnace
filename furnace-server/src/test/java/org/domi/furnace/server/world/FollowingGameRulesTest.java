package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** 네더·엔드 규칙이 주 오버월드를 따르다가(바닐라 DerivedLevelData) 한 월드만 바꾼 규칙만 갈라지는 것(Paper: 차원마다 level.dat). */
class FollowingGameRulesTest {

    @Test
    void commandChangesTheSharedValueFromEitherSide() {
        GameRules main = new GameRules();
        GameRules nether = main.derive(Map.of());
        nether.set("keepInventory", 1);
        assertTrue(main.getBoolean("keepInventory"), "네더에서 친 /gamerule 도 함께 쓰는 값을 바꾼다");
        main.set("randomTickSpeed", 9);
        assertEquals(9, nether.getInt("randomTickSpeed"));
        assertTrue(nether.separated().isEmpty());
        assertEquals(main.toStrings(), nether.toStrings());
    }

    @Test
    void pluginChangeStaysInOneWorld() {
        GameRules main = new GameRules();
        GameRules nether = main.derive(Map.of()), end = main.derive(Map.of());
        nether.setOnly("doMobSpawning", 0);
        assertTrue(main.getBoolean("doMobSpawning"));
        assertTrue(end.getBoolean("doMobSpawning"));
        assertEquals(Map.of("doMobSpawning", "false"), nether.separated());

        main.setOnly("keepInventory", 1);
        assertFalse(nether.getBoolean("keepInventory"), "주 오버월드만 바꾸면 따르던 월드는 옛 값");
        assertFalse(end.getBoolean("keepInventory"));
        main.set("keepInventory", 1);
        assertFalse(end.getBoolean("keepInventory"), "갈라진 규칙은 명령도 그 월드만 바꾼다");
        end.set("keepInventory", 1);
        assertTrue(end.getBoolean("keepInventory"));
        assertFalse(nether.getBoolean("keepInventory"));
    }

    @Test
    void settingEveryWorldToOneValueFollowsAgain() {
        GameRules main = new GameRules();
        GameRules nether = main.derive(Map.of());
        for (GameRules r : List.of(main, nether)) r.setOnly("keepInventory", 1);   // for (World w : getWorlds()) w.setGameRule(..)
        assertTrue(nether.getBoolean("keepInventory"));
        assertTrue(nether.separated().isEmpty(), "같은 값이면 다시 따른다");
        main.set("keepInventory", 0);
        assertFalse(nether.getBoolean("keepInventory"));

        nether.setOnly("spawnRadius", 3);
        main.set("spawnRadius", 5);
        nether.rejoin("spawnRadius", 5);
        assertEquals(5, nether.getInt("spawnRadius"));
        assertTrue(nether.separated().isEmpty());
    }

    @Test
    void listenersHearOnlyTheirOwnValue() {
        GameRules main = new GameRules();
        GameRules nether = main.derive(Map.of());
        List<String> heard = new ArrayList<>();
        main.onChange((r, v) -> heard.add("main " + r.name() + "=" + v));
        nether.onChange((r, v) -> heard.add("nether " + r.name() + "=" + v));
        nether.set("reducedDebugInfo", 1);
        assertTrue(nether.reads(main, "reducedDebugInfo"));
        nether.setOnly("reducedDebugInfo", 0);
        assertFalse(nether.reads(main, "reducedDebugInfo"));
        main.setOnly("doLimitedCrafting", 1);
        assertEquals(List.of("main reducedDebugInfo=1", "nether reducedDebugInfo=0", "main doLimitedCrafting=1"), heard);
    }

    @Test
    void pluginRulesKeepAValuePerWorld() {
        GameRules main = GameRules.fromStrings(Map.of("game:lives", "4"));
        GameRules nether = main.derive(Map.of("game:lives", "8", "fallDamage", "false"));
        GameRules extra = GameRules.fromStrings(Map.of("game:lives", "6"));
        var lives = new GameRules.Rule("game:lives", GameRules.Type.INTEGER, 3, 1, 10);
        var arena = new GameRules.Rule("game:arena", GameRules.Type.BOOLEAN, 1, 0, 1);
        main.register("Game", lives);
        main.register("Game", arena);
        for (GameRules r : List.of(nether, extra)) {
            r.adoptCustom(main);
            r.adoptCustom(main);   // 두 번 불러도 된다
        }
        assertEquals(List.of(4, 8, 6), List.of(main.getInt("game:lives"), nether.getInt("game:lives"), extra.getInt("game:lives")));
        assertTrue(nether.getBoolean("game:arena") && extra.getBoolean("game:arena"));
        assertEquals(Map.of("game:lives", "8", "fallDamage", "false"), nether.separated());
        for (GameRules r : List.of(main, nether, extra)) r.unregisterOwner("Game");
        assertEquals("8", nether.separated().get("game:lives"), "플러그인이 꺼져도 값은 남는다");
        assertFalse(nether.separated().containsKey("game:arena"));
        assertEquals("6", extra.toStrings().get("game:lives"));
    }
}

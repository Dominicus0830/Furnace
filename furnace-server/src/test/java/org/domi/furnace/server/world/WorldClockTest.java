// 전역 시간·날씨 틱: 바닐라 advanceWeatherCycle·tickTime 의 순서와 패킷.
package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.play.GameEvent;
import org.domi.furnace.server.net.protocol.play.SetTime;
import org.junit.jupiter.api.Test;

class WorldClockTest {

    @Test
    void timeAdvancesAndSyncsEvery20Ticks() {
        WorldClock c = new WorldClock();
        c.restore(100, 5000, 0, 1000, 1000, false, false);
        GameRules rules = new GameRules();
        List<Packet> out = new ArrayList<>();
        for (int i = 0; i < 20; i++) c.tick(rules, out::add);
        assertEquals(120, c.gameTime());
        assertEquals(5020, c.dayTime());
        assertEquals(1, out.stream().filter(p -> p instanceof SetTime).count());
        rules.set("doDaylightCycle", 0);
        c.tick(rules, out::add);
        assertEquals(121, c.gameTime());
        assertEquals(5020, c.dayTime(), "doDaylightCycle=false 면 하루 시간 정지");
        assertEquals(new SetTime(121, 5020, false), c.timePacket(rules));
    }

    @Test
    void rainStartsAfterCountdownAndFadesIn() {
        WorldClock c = new WorldClock();
        c.restore(0, 0, 0, 3, 50000, false, false);
        GameRules rules = new GameRules();
        List<Packet> out = new ArrayList<>();
        for (int i = 0; i < 3; i++) c.tick(rules, out::add);
        assertTrue(c.rainingFlag(), "rainTime 이 0 이 되는 틱에 비가 시작");
        assertFalse(c.isRaining(), "강도는 아직 0.2 이하");
        out.clear();
        for (int i = 0; i < 30 && !c.isRaining(); i++) c.tick(rules, out::add);
        assertTrue(c.isRaining());
        assertTrue(out.stream().anyMatch(p -> p instanceof GameEvent g && g.event() == GameEvent.START_RAINING));
    }

    @Test
    void clearWeatherTimeHoldsClear() {
        WorldClock c = new WorldClock();
        c.restore(0, 0, 0, 0, 0, true, true);
        c.setWeatherParameters(100, 0, false, false);
        GameRules rules = new GameRules();
        for (int i = 0; i < 99; i++) c.tick(rules, p -> {});
        assertFalse(c.rainingFlag());
        assertEquals(1, c.clearWeatherTime());
        assertEquals(1, c.rainTime(), "맑음 유지 중에는 rainTime=1 로 고정");
    }

    @Test
    void gameRulesRoundTrip() {
        GameRules g = GameRules.fromStrings(java.util.Map.of("keepInventory", "true", "randomTickSpeed", "abc", "unknownRule", "1"));
        assertTrue(g.getBoolean("keepInventory"));
        assertEquals(0, g.getInt("randomTickSpeed"), "잘못된 정수는 경고 후 0(바닐라)");
        assertEquals(53, GameRules.RULES.size());
        assertFalse(g.toStrings().containsKey("minecartMaxSpeed"), "마인카트 실험 기능이 꺼져 있으면 없는 규칙");
        assertEquals("true", g.toStrings().get("keepInventory"));
        assertEquals(org.domi.furnace.server.world.storage.LevelData.DEFAULT_GAME_RULES.keySet(), new GameRules().toStrings().keySet());
    }

    @Test
    void thunderNeedsRainStrengthTimesThunderAbove0_9() {
        // 바닐라 Level.isThundering: getThunderLevel(1.0F)(= 천둥 세기 × 비 세기) > 0.9. 둘 다 1.0 에서 맑아지면 틱마다 0.01 씩 같이 내려가
        // (1 - 0.01n)^2 > 0.9 ⇔ n <= 5. 천둥 세기만 보면(옛 식) n <= 9 까지 참이라 4틱 늦게 꺼졌다.
        WorldClock c = new WorldClock();
        c.restore(0, 0, 0, 100000, 100000, true, true);
        assertTrue(c.isThundering());
        c.setWeatherParameters(100000, 0, false, false);
        GameRules rules = new GameRules();
        for (int n = 1; n <= 5; n++) {
            c.tick(rules, p -> {});
            assertTrue(c.isThundering(), "n=" + n);
        }
        c.tick(rules, p -> {});
        assertFalse(c.isThundering(), "n=6: 0.94^2 = 0.8836");
        assertTrue(c.thunderLevel() > 0.9f, "천둥 세기만 보면 아직 0.9 위 — 옛 식과 다른 지점");
    }

    @Test
    void rainThresholdUsesTheDoubleComparisonOfTheLerpedLevel() {
        WorldClock c = new WorldClock();
        c.restore(0, 0, 0, 0, 0, false, false);
        c.setWeatherParameters(0, 100000, true, false);
        GameRules rules = new GameRules();
        for (int n = 1; n <= 40; n++) {
            c.tick(rules, p -> {});
            float lerped = org.domi.furnace.server.entity.ai.control.Mth.lerp(1.0F, n == 1 ? 0f : c.rainLevel() - 0.01f, c.rainLevel());
            assertEquals((double) lerped > 0.2, c.isRaining(), "n=" + n + " level=" + c.rainLevel());
        }
        assertTrue(c.isRaining());
    }

    @Test
    void skyDarkenFormula() {
        // updateSkyBrightness: (int)((1 - d2*d0*d1) * 11), d0 = 1 - rain*5/16, d1 = 1 - thunder*5/16, d2 = 0.5 + 2*clamp(cos(tod*2pi), -0.25, 0.25)
        assertEquals(0, org.domi.furnace.server.block.BlockLevel.skyDarkenOf(0f, 0f, 0f), "한낮 맑음");
        assertEquals(11, org.domi.furnace.server.block.BlockLevel.skyDarkenOf(0f, 0f, 0.5f), "한밤");
        assertEquals(3, org.domi.furnace.server.block.BlockLevel.skyDarkenOf(1f, 0f, 0f), "한낮 비");
        assertEquals(5, org.domi.furnace.server.block.BlockLevel.skyDarkenOf(1f, 1f, 0f), "한낮 비+천둥(천둥 세기는 비 세기가 이미 곱해진 값)");
        assertEquals(5, org.domi.furnace.server.block.BlockLevel.skyDarken(1f, 1f, 0f), "옛 호출(곱하기 전 천둥)도 같은 값");
    }
}

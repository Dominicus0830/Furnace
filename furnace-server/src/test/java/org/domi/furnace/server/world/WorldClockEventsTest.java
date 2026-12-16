// 날씨·시각 이벤트(WeatherChangeEvent·ThunderChangeEvent·TimeSkipEvent)의 서버 쪽 계약: 바뀌기 직전에 원인과 함께 묻고,
// 취소하면 바꾸지 않는다. Paper PrimaryLevelData.setRaining/setThundering·ServerLevel 밤 건너뛰기·TimeCommand 와 같은 순서.
package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class WorldClockEventsTest {

    /** 불린 이벤트를 "rain:true:원인" 꼴로 모으고, 지정한 종류는 취소한다. */
    private static final class Recorder implements WorldClock.Hooks {
        final List<String> calls = new ArrayList<>();
        boolean cancelRain, cancelThunder, cancelSkip;
        long skipOverride = Long.MIN_VALUE;

        @Override public boolean rain(String dim, boolean to, int cause) { calls.add("rain:" + to + ":" + cause); return !cancelRain; }
        @Override public boolean thunder(String dim, boolean to, int cause) { calls.add("thunder:" + to + ":" + cause); return !cancelThunder; }
        @Override public OptionalLong timeSkip(String dim, int reason, long amount) {
            calls.add("skip:" + reason + ":" + amount);
            return cancelSkip ? OptionalLong.empty() : OptionalLong.of(skipOverride == Long.MIN_VALUE ? amount : skipOverride);
        }
    }

    private static WorldClock clock(Recorder r, int rainTime, boolean raining, boolean thundering) {
        WorldClock c = new WorldClock();
        c.restore(0, 6000, 0, rainTime, 50000, raining, thundering);
        c.hooks(r);
        return c;
    }

    @Test
    void naturalRainChangeAsksFirstAndCancelKeepsTheValue() {
        var r = new Recorder();
        r.cancelRain = true;
        var c = clock(r, 1, false, false);
        c.tickWeather(new GameRules(), p -> { }, p -> { });
        assertEquals(List.of("rain:true:" + WorldClock.CAUSE_NATURAL), r.calls, "시간이 0 이 되는 틱에 NATURAL 로 한 번 묻는다(천둥은 그대로라 묻지 않는다)");
        assertFalse(c.rainingFlag(), "취소하면 비가 시작되지 않는다");
    }

    @Test
    void unchangedValuesAskNothing() {
        var r = new Recorder();
        var c = clock(r, 1000, false, false);
        c.tickWeather(new GameRules(), p -> { }, p -> { });
        assertTrue(r.calls.isEmpty(), "값이 같으면 이벤트를 부르지 않는다");
    }

    @Test
    void weatherCommandAsksRainThenThunderWithCommandCause() {
        var r = new Recorder();
        var c = clock(r, 1000, false, false);
        c.setWeatherParameters("minecraft:overworld", 0, 3000, true, true);
        assertEquals(List.of("rain:true:" + WorldClock.CAUSE_COMMAND, "thunder:true:" + WorldClock.CAUSE_COMMAND), r.calls);
        assertTrue(c.rainingFlag() && c.thunderingFlag());
        assertEquals(3000, c.rainTime(), "시간 상수는 이벤트와 상관없이 정해진다");
    }

    @Test
    void pluginApiUsesPluginCauseAndCancelKeepsOnlyThatValue() {
        var r = new Recorder();
        r.cancelRain = true;
        var c = clock(r, 1000, false, false);
        c.setWeather(true, true, null, null, null);
        assertEquals(List.of("rain:true:" + WorldClock.CAUSE_PLUGIN, "thunder:true:" + WorldClock.CAUSE_PLUGIN), r.calls);
        assertFalse(c.rainingFlag(), "비만 취소");
        assertTrue(c.thunderingFlag());
    }

    @Test
    void nightSkipAsksTimeSkipBeforeMovingAndCancelAlsoKeepsSleepersInBed() {
        var r = new Recorder();
        r.cancelSkip = true;
        var c = clock(r, 1000, false, false);
        int[] woke = {0};
        c.skipNight(new GameRules(), () -> woke[0]++);
        assertEquals(List.of("skip:" + WorldClock.SKIP_NIGHT_SKIP + ":" + (24000 - 6000)), r.calls);
        assertEquals(6000, c.dayTime(), "취소하면 시각이 그대로");
        assertEquals(0, woke[0], "Paper 는 취소하면 깨우지도 않는다");
    }

    @Test
    void nightSkipUsesThePluginAmountAndSleepResetUsesSleepCause() {
        var r = new Recorder();
        r.skipOverride = 1234;
        var c = clock(r, 50000, true, true);   // 비·천둥 중
        for (int i = 0; i < 200; i++) c.tickWeather(new GameRules(), p -> { }, p -> { });   // 비가 강해져 isRaining
        r.calls.clear();
        int[] woke = {0};
        c.skipNight(new GameRules(), () -> woke[0]++);
        assertEquals(6000 + 1234, c.dayTime(), "플러그인이 고친 양만큼만 건너뛴다");
        assertEquals(1, woke[0]);
        assertEquals(List.of("skip:2:18000", "rain:false:" + WorldClock.CAUSE_SLEEP, "thunder:false:" + WorldClock.CAUSE_SLEEP), r.calls);
        assertEquals(0, c.rainTime());
        assertEquals(0, c.thunderTime());
    }

    @Test
    void sleepWeatherResetCancelKeepsTheTimersOfTheStillOnWeather() {
        var r = new Recorder();
        r.cancelRain = true;
        var c = clock(r, 777, true, false);
        c.resetWeatherCycle();
        assertTrue(c.rainingFlag(), "취소하면 비가 계속");
        assertEquals(777, c.rainTime(), "Paper resetWeatherCycle: 아직 비가 오면 rainTime 은 0 이 되지 않는다");
    }

    @Test
    void daylightCycleOffSkipsTheTimeEventButStillWakes() {
        var r = new Recorder();
        var c = clock(r, 1000, false, false);
        var rules = new GameRules();
        rules.set("doDaylightCycle", 0);
        int[] woke = {0};
        c.skipNight(rules, () -> woke[0]++);
        assertTrue(r.calls.isEmpty(), "doDaylightCycle=false 면 TimeSkipEvent 를 부르지 않는다");
        assertEquals(1, woke[0]);
        assertEquals(6000, c.dayTime());
    }
}

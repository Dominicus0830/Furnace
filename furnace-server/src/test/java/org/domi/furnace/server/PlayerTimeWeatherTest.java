package org.domi.furnace.server;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.domi.furnace.api.entity.PlayerWeather;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.net.protocol.play.GameEvent;
import org.junit.jupiter.api.Test;

/** 플레이어별 시간·날씨(Paper ServerPlayer.getPlayerTime·setPlayerWeather·tickWeather·updateWeather)를 바이트코드 그대로 옮겼는지. */
class PlayerTimeWeatherTest {

    /** 다음 GameEvent 프레임(패킷 번호 → 종류 1바이트 → 값 float)을 읽는다. 없으면 null. */
    private static Ev next(ConcurrentEmbeddedChannel ch) {
        ch.runPendingTasks();
        ch.flushOutbound();
        Object o = ch.readOutbound();
        if (!(o instanceof io.netty.buffer.ByteBuf b)) return null;
        try {
            org.domi.furnace.server.net.io.Types.readVarInt(b);   // 패킷 번호
            return new Ev(b.readUnsignedByte(), b.readFloat());
        } finally {
            b.release();
        }
    }

    private record Ev(int event, float value) { }

    private static boolean empty(ConcurrentEmbeddedChannel ch) {
        ch.runPendingTasks();
        ch.flushOutbound();
        return ch.readOutbound() == null;
    }

    @Test
    void playerTime_relativeAndAbsolute() {
        Player p = new Player(1, UUID.randomUUID(), "A", new ConcurrentEmbeddedChannel());
        assertEquals(30500L, p.playerTime(30500L));          // 기본: 어긋남 0·상대 → 월드 시간 그대로
        p.setPlayerTime(1000L, true);
        assertEquals(31500L, p.playerTime(30500L));          // 상대: 하루 시간 + 어긋남
        p.setPlayerTime(1000L, false);
        assertEquals(30500L - 30500L % 24000L + 1000L, p.playerTime(30500L));   // 절대: 그날 0시 + 어긋남
    }

    @Test
    void setPlayerWeather_nonPluginDoesNotOverride_andQuirkEvents() {
        ConcurrentEmbeddedChannel ch = new ConcurrentEmbeddedChannel();
        Player p = new Player(1, UUID.randomUUID(), "A", ch);
        p.setPlayerWeather(PlayerWeather.DOWNFALL, true);
        assertEquals(PlayerWeather.DOWNFALL, p.playerWeather());
        Ev g = next(ch);
        assertNotNull(g);
        assertEquals(GameEvent.STOP_RAINING, g.event());   // Paper(CraftBukkit): DOWNFALL 이 STOP_RAINING 을 보낸다
        p.setPlayerWeather(PlayerWeather.CLEAR, false);    // plugin=false 이고 이미 정해져 있으면 무시
        assertEquals(PlayerWeather.DOWNFALL, p.playerWeather());
        assertTrue(empty(ch));
        p.resetPlayerWeather(false);
        assertNull(p.playerWeather());
        assertEquals(GameEvent.START_RAINING, next(ch).event());   // CLEAR → START_RAINING
    }

    @Test
    void pluginRain_rampsByHundredthsAndThunderFollowsType() {
        ConcurrentEmbeddedChannel ch = new ConcurrentEmbeddedChannel();
        Player p = new Player(1, UUID.randomUUID(), "A", ch);
        p.setPlayerWeather(PlayerWeather.DOWNFALL, true);
        next(ch);
        p.tickPluginWeather();
        p.updatePluginWeather(0f, 0f, 0f, 0f);
        Ev rain = next(ch);
        assertEquals(GameEvent.RAIN_LEVEL_CHANGE, rain.event());
        assertEquals(0.01f, rain.value(), 1e-6f);
        for (int i = 0; i < 200; i++) p.tickPluginWeather();   // 1.0 에서 멈춘다
        while (next(ch) != null) { }
        p.tickPluginWeather();
        p.updatePluginWeather(0f, 0f, 0f, 0f);
        assertTrue(empty(ch));                                  // 더 안 변하면 보내지 않는다
        p.updatePluginWeather(0f, 0f, 0f, 0.5f);                // 월드 천둥이 바뀌면 DOWNFALL 은 그 값
        assertEquals(0.5f, next(ch).value(), 1e-6f);
        p.setPlayerWeather(PlayerWeather.CLEAR, true);
        next(ch);
        p.updatePluginWeather(0f, 0f, 0f, 0.5f);                // CLEAR 는 천둥 0
        assertEquals(0f, next(ch).value(), 1e-6f);
    }
}

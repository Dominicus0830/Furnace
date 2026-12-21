// 다른 패키지 시험이 쓰는 시험용 플레이어(PlayerVitalsTest.TestEnv 가 패키지 전용이라 여기서 대신 만든다).
package org.domi.furnace.server.entity;

import org.domi.furnace.server.plugin.GameEvents;
import org.domi.furnace.server.world.GameMode;

public final class TestPlayers {

    private TestPlayers() {}

    /** 서바이벌 플레이어 하나. 플러그인 이벤트 입구는 events. */
    public static Player survival(GameEvents events) {
        var env = new PlayerVitalsTest.TestEnv();
        env.events = events;
        var p = new Player(9, java.util.UUID.randomUUID(), "Alex", new org.domi.furnace.server.ConcurrentEmbeddedChannel());
        p.vitals().env(env);
        p.vitals().loadGameTypes(null, GameMode.SURVIVAL, false);
        return p;
    }
}

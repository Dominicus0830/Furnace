// LightningStrikeEvent: 원인을 정해 번개를 직접 만드는 곳(천둥 날씨·삼지창·스켈레톤 함정)은 넣기 전에 묻고, 취소하면 번개가 월드에 없다.
// 명령·API·스포너가 만든 번개는 스폰 이유로 원인이 정해져 EntitySpawnEvent 대신 이 이벤트가 온다(Paper doEntityAddEventCalling).
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.Test;

class LightningStrikeEventTest {

    private static DimensionTestLevel levelAsking(List<Integer> causes, boolean allow) {
        var level = new DimensionTestLevel("minecraft:overworld");
        level.events = new GameEvents() {
            @Override public boolean lightningStrike(Entity bolt, int cause) {
                assertInstanceOf(LightningBolt.class, bolt);
                causes.add(cause);
                return allow;
            }
        };
        return level;
    }

    @Test
    void strikeAsksWithTheCauseAndCancelKeepsTheBoltOut() {
        var causes = new ArrayList<Integer>();
        var level = levelAsking(causes, false);
        var bolt = new LightningBolt(level, level.nextEntityId());
        bolt.moveTo(0.5, 64, 0.5, 0f, 0f);
        assertFalse(level.strikeLightning(bolt, GameEvents.LIGHTNING_TRAP));
        assertEquals(List.of(GameEvents.LIGHTNING_TRAP), causes);
        assertTrue(level.entities().get(bolt.id()) == null, "취소하면 월드에 들어가지 않는다");
    }

    @Test
    void strikeAllowedAddsTheBoltOnce() {
        var causes = new ArrayList<Integer>();
        var level = levelAsking(causes, true);
        var bolt = new LightningBolt(level, level.nextEntityId());
        bolt.moveTo(0.5, 64, 0.5, 0f, 0f);
        assertTrue(level.strikeLightning(bolt, GameEvents.LIGHTNING_WEATHER));
        assertEquals(List.of(GameEvents.LIGHTNING_WEATHER), causes, "넣을 때 한 번 더 묻지 않는다(기본 스폰은 이미 거쳤다)");
        assertSame(bolt, level.entities().get(bolt.id()));
    }
}

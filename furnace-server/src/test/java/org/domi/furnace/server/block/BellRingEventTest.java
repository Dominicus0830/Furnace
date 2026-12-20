// 종 울리기(Paper BellRingEvent): 울리기 직전에 방향·울린 쪽과 함께 불리고, 취소하면 울리지 않는다(소리·흔들림 없음).
package org.domi.furnace.server.block;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.block.types.BellBlock;
import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.Test;

class BellRingEventTest {

    static final Pos AT = new Pos(0, -50, 0);

    static final class Lvl extends BlockPlacementTest.TestLevel {
        boolean cancel;
        final List<Integer> dirs = new ArrayList<>();
        final List<String> sounds = new ArrayList<>();
        @Override public GameEvents gameEvents() {
            return new GameEvents() {
                @Override public boolean bellRing(String d, Pos p, int dir, Object ringer) { dirs.add(dir); return !cancel; }
            };
        }
        @Override public void playSound(BlockActor except, Pos pos, String sound, String source, float volume, float pitch) { sounds.add(sound); }
    }

    @Test
    void cancelledRingMakesNoSoundAndReportsFalse() {
        var level = new Lvl();
        level.setBlock(AT, B.defaultState("minecraft:bell"), 3);
        var bell = (BellBlock) BlockBehaviors.of(level.getBlockState(AT));

        level.cancel = true;
        assertFalse(bell.attemptToRing(null, level, AT, Dir.NORTH));
        assertEquals(List.of(Dir.NORTH), level.dirs);
        assertTrue(level.sounds.isEmpty());

        level.cancel = false;
        assertTrue(bell.attemptToRing(null, level, AT, Dir.NORTH));
        assertEquals(List.of("minecraft:block.bell.use"), level.sounds);
    }
}

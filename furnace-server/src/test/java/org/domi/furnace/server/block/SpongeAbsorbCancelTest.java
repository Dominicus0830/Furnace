package org.domi.furnace.server.block;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.Test;

/** 스펀지 흡수 이벤트를 취소하면 물과 스펀지가 그대로다. */
class SpongeAbsorbCancelTest {

    static final class Lvl extends BlockPlacementTest.TestLevel {
        boolean cancel = true;
        int asked;
        @Override public GameEvents gameEvents() {
            return new GameEvents() {
                @Override public boolean wantsSpongeAbsorb() { return true; }
                @Override public List<long[]> spongeAbsorb(String d, Pos p, List<long[]> blocks) { asked++; return cancel ? null : blocks; }
            };
        }
    }

    static final Pos SPONGE = new Pos(0, -60, 0), WATER = new Pos(1, -60, 0);

    @Test
    void cancelledAbsorbKeepsWaterAndDrySponge() {
        var l = new Lvl();
        l.setBlock(WATER, B.defaultState("minecraft:water"), 3);
        l.setBlock(SPONGE, B.defaultState("minecraft:sponge"), 3);
        assertEquals(1, l.asked);
        assertEquals(B.defaultState("minecraft:sponge"), l.getBlockState(SPONGE));
        assertEquals(B.defaultState("minecraft:water"), l.getBlockState(WATER));
        l.cancel = false;
        l.setBlock(SPONGE, B.defaultState("minecraft:air"), 3);
        l.setBlock(SPONGE, B.defaultState("minecraft:sponge"), 3);
        assertEquals(B.defaultState("minecraft:wet_sponge"), l.getBlockState(SPONGE));
        assertEquals(B.defaultState("minecraft:air"), l.getBlockState(WATER));
    }
}

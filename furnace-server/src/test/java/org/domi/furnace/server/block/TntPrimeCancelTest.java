package org.domi.furnace.server.block;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.Test;

/** TNT 점화 이벤트를 취소하면 TNT 블록이 그대로다. */
class TntPrimeCancelTest {

    static final class Lvl extends BlockPlacementTest.TestLevel {
        final List<String> asked = new ArrayList<>();
        @Override public GameEvents gameEvents() {
            return new GameEvents() {
                @Override public boolean tntPrime(String d, Pos p, String cause, Object who, Pos source) {
                    asked.add(cause);
                    return false;
                }
            };
        }
    }

    @Test
    void cancelledPrimeKeepsTheTntBlock() {
        var l = new Lvl();
        var tnt = new Pos(0, -60, 0);
        l.setBlock(tnt, B.defaultState("minecraft:tnt"), 3);
        l.setBlock(new Pos(1, -60, 0), B.defaultState("minecraft:redstone_block"), 3);
        assertEquals(B.defaultState("minecraft:tnt"), l.getBlockState(tnt));
        assertEquals("REDSTONE", l.asked.get(0));
    }
}

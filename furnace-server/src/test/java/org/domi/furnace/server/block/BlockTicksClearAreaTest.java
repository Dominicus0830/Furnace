package org.domi.furnace.server.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BlockTicksClearAreaTest {

    @Test
    void removesOnlyTicksInsideTheBox() {
        BlockTicks ticks = new BlockTicks();
        Pos inside = new Pos(1, 2, 3), outside = new Pos(5, 2, 3), farChunk = new Pos(40, 2, 3);
        ticks.schedule(inside, 1, 10, 0, 1);
        ticks.schedule(outside, 1, 20, 0, 2);
        ticks.schedule(farChunk, 1, 10, 0, 3);
        ticks.clearArea(0, 0, 0, 4, 4, 4);
        assertFalse(ticks.hasScheduledTick(inside, 1));
        assertTrue(ticks.hasScheduledTick(outside, 1));
        assertTrue(ticks.hasScheduledTick(farChunk, 1));
        assertEquals(2, ticks.size());
        ticks.schedule(inside, 1, 30, 0, 4);
        assertTrue(ticks.hasScheduledTick(inside, 1));
    }
}

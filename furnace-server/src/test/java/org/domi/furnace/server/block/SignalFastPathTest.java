// 신호 계산(BlockLevel 의 SignalGetter 식)이 좌표 객체·부르지 않아도 되는 블록을 건너뛰어도, 칸마다 그대로 묻는 바닐라 식과 같은 값인가.
package org.domi.furnace.server.block;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Random;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.item.ItemContext;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class SignalFastPathTest {
    private static final String[] BLOCKS = {"air", "stone", "glass", "redstone_block", "redstone_torch", "redstone_wall_torch", "lever", "stone_button", "repeater", "comparator",
            "observer", "redstone_wire", "redstone_wire", "redstone_wire", "stone_pressure_plate", "light_weighted_pressure_plate", "daylight_detector", "target", "tripwire_hook",
            "trapped_chest", "detector_rail", "lectern", "lightning_rod", "sculk_sensor", "calibrated_sculk_sensor", "jukebox", "oak_slab", "piston"};
    private static final int WIRE = B.id("redstone_wire");

    @BeforeAll
    static void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    @Test
    void sameAsAskingEveryCell() {
        Random r = new Random(3);
        var level = new BlockPlacementTest.TestLevel();
        int powered = 0;
        for (int round = 0; round < 40; round++) {
            for (int x = 0; x < 8; x++) for (int y = 100; y < 106; y++) for (int z = 0; z < 8; z++) {
                int block = B.id(BLOCKS[r.nextInt(BLOCKS.length)]);
                level.setBlock(new Pos(x, y, z), Blocks.get().firstState(block) + r.nextInt(Blocks.get().stateCountOf(block)), 2 | 16 | 32);
            }
            for (int x = -1; x < 9; x++) for (int y = 99; y < 107; y++) for (int z = -1; z < 9; z++) {
                Pos p = new Pos(x, y, z);
                assertEquals(directTo(level, p, -1), level.getDirectSignalTo(p), "직접 " + p);
                for (int d : Dir.ALL) assertEquals(signal(level, p, d, -1), level.getSignal(p, d), "신호 " + p + " " + d);
                int best = best(level, p, -1);
                assertEquals(best, level.getBestNeighborSignal(p), "최댓값 " + p);
                assertEquals(best > 0, level.hasNeighborSignal(p), "있음 " + p);
                assertEquals(best(level, p, WIRE), level.getBestNeighborSignal(p, WIRE), "가루 뺀 최댓값 " + p);
                if (best > 0) powered++;
            }
        }
        assertTrue(powered > 1000, "신호가 있는 칸이 너무 적다: " + powered);
    }

    // ---- 바닐라 SignalGetter 그대로(mute 블록은 0)

    private static int direct(BlockLevel l, Pos p, int d, int mute) {
        int s = l.getBlockState(p);
        return B.block(s) == mute ? 0 : BlockBehaviors.of(s).getDirectSignal(s, l, p, d);
    }

    private static int directTo(BlockLevel l, Pos p, int mute) {
        int best = 0;
        for (int d : Dir.ALL) best = Math.max(best, direct(l, p.relative(d), d, mute));
        return best;
    }

    private static int signal(BlockLevel l, Pos p, int d, int mute) {
        int s = l.getBlockState(p);
        BlockBehavior b = BlockBehaviors.of(s);
        int i = B.block(s) == mute ? 0 : b.getSignal(s, l, p, d);
        return b.isRedstoneConductor(s, l, p) ? Math.max(i, directTo(l, p, mute)) : i;
    }

    private static int best(BlockLevel l, Pos p, int mute) {
        int best = 0;
        for (int d : Dir.ALL) best = Math.max(best, signal(l, p.relative(d), d, mute));
        return best;
    }
}

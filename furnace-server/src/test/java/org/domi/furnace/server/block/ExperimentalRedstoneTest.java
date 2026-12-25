// 1.21.3 redstone_experiments: 새 가루 계산이 가라앉은 뒤의 세기는 기본 계산과 같고, 모든 가루가 제 목표 세기다.
package org.domi.furnace.server.block;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Random;
import java.util.Set;
import org.domi.furnace.server.block.types.RedStoneWireBlock;
import org.domi.furnace.server.data.FeatureFlags;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

class ExperimentalRedstoneTest {

    private static final int SIZE = 14;

    @AfterAll
    static void restore() { FeatureFlags.install(Set.of(FeatureFlags.VANILLA)); }

    private static void mode(boolean experiments) {
        FeatureFlags.install(experiments ? Set.of(FeatureFlags.VANILLA, FeatureFlags.REDSTONE_EXPERIMENTS) : Set.of(FeatureFlags.VANILLA));
    }

    /** 돌바닥 위 가루 밭. 몇 칸은 돌 받침을 올려 가루가 벽을 타고 오르내린다. */
    private static BlockPlacementTest.TestLevel field(Random random) {
        var level = new BlockPlacementTest.TestLevel();
        for (int x = 0; x < SIZE; x++) for (int z = 0; z < SIZE; z++) level.setBlock(new Pos(x, -61, z), B.defaultState("minecraft:stone"), 2);
        for (int x = 0; x < SIZE; x++) for (int z = 0; z < SIZE; z++) {
            int roll = random.nextInt(10);
            Pos p = new Pos(x, -60, z);
            if (roll == 0) {
                level.setBlock(p, B.defaultState("minecraft:stone"), 3);
                p = p.above();
            }
            if (roll < 8) level.setBlock(p, B.defaultState("minecraft:redstone_wire"), 3);
        }
        return level;
    }

    private static int power(BlockPlacementTest.TestLevel level, Pos p) {
        int state = level.getBlockState(p);
        return B.is(state, B.id("redstone_wire")) ? B.prop("power").intValue(state) : -1;
    }

    @Test
    void settledPowerMatchesDefaultEvaluator() {
        for (int seed = 0; seed < 6; seed++) {
            mode(false);
            var plain = field(new Random(seed));
            mode(true);
            var next = field(new Random(seed));
            var random = new Random(1000 + seed);
            var source = B.defaultState("minecraft:redstone_block");
            for (int step = 0; step < 120; step++) {
                Pos p = new Pos(random.nextInt(SIZE), -60, random.nextInt(SIZE));
                boolean remove = B.is(plain.getBlockState(p), B.id("redstone_block"));
                for (boolean experiments : new boolean[] {false, true}) {
                    mode(experiments);
                    var level = experiments ? next : plain;
                    // 가루를 원천으로 바로 바꾸면 알림의 출처가 가루라 실험 계산은 흘려버린다(바닐라와 같다) — 먼저 비운다
                    if (!remove) level.setBlock(p, 0, 3);
                    level.setBlock(p, remove ? 0 : source, 3);
                }
                for (int x = 0; x < SIZE; x++) for (int z = 0; z < SIZE; z++) for (int y = -60; y <= -59; y++) {
                    Pos at = new Pos(x, y, z);
                    String where = "seed " + seed + " step " + step + " " + at;
                    assertEquals(power(plain, at), power(next, at), where);
                    if (power(next, at) >= 0) {
                        var wire = (RedStoneWireBlock) B.behavior(next.getBlockState(at));
                        assertEquals(wire.calculateTargetStrength(next, at), power(next, at), where);
                    }
                }
            }
        }
    }
}

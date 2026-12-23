// MoveToBlockGoal 의 칸 찾기: 목표 블록이 없는 구역을 건너뛰어도 모든 칸을 물을 때와 같은 칸을 고르는가.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.IntPredicate;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.ai.goal.MoveToBlockGoal;
import org.junit.jupiter.api.Test;

class MoveToBlockGoalMaskTest {
    private static final class Seek extends MoveToBlockGoal {
        final boolean masked;
        int asked;

        Seek(PathfinderMob mob, int range, int vertical, int start, boolean masked) {
            super(mob, 1.0, range, vertical);
            this.verticalSearchStart = start;
            this.masked = masked;
        }

        Pos find() { return findNearestBlock() ? blockPos : null; }

        @Override protected IntPredicate targetStates() { return masked ? s -> B.is(s, "minecraft:turtle_egg") : null; }

        @Override
        protected boolean isValidTarget(BlockLevel level, Pos pos) {
            asked++;
            return B.is(level.getBlockState(pos), "minecraft:turtle_egg") && B.isAir(level.getBlockState(pos.above()));
        }
    }

    @Test
    void picksSameCellAsFullScan() {
        var rnd = new java.util.Random(3);
        int egg = B.defaultState(B.id("minecraft:turtle_egg")), stone = B.defaultState(B.id("minecraft:stone")), found = 0, skipped = 0;
        for (int round = 0; round < 60; round++) {
            var level = new BlockPlacementTest.TestLevel();
            int y0 = round % 3 == 0 ? level.minBuildHeight() : -20 + rnd.nextInt(40);   // 세계 바닥에 걸친 상자도
            PathfinderMob mob = (PathfinderMob) Entities.create(level, "minecraft:zombie");
            mob.moveTo(rnd.nextInt(24) - 4 + 0.5, y0 + 1, rnd.nextInt(24) - 4 + 0.5, 0, 0);
            for (int i = rnd.nextInt(12); i > 0; i--) {   // 0~11개, 가끔 위가 막혀 거절되는 알
                Pos p = new Pos(rnd.nextInt(48) - 16, Math.max(level.minBuildHeight(), y0 + rnd.nextInt(8) - 4), rnd.nextInt(48) - 16);
                level.setBlock(p, egg, 2);
                if (rnd.nextInt(3) == 0) level.setBlock(p.above(), stone, 2);
            }
            int range = 4 + rnd.nextInt(21), vertical = 1 + rnd.nextInt(6), start = rnd.nextBoolean() ? 0 : -Math.min(2, vertical);
            Seek full = new Seek(mob, range, vertical, start, false), masked = new Seek(mob, range, vertical, start, true);
            Pos want = full.find();
            assertEquals(want, masked.find(), "판 " + round);
            assertTrue(masked.asked <= full.asked, "더 묻지 않는다");
            if (want != null) found++;
            if (masked.asked < full.asked) skipped++;
        }
        assertTrue(found >= 15 && skipped >= 20, "찾은 판 " + found + ", 건너뛴 판 " + skipped);
    }
}

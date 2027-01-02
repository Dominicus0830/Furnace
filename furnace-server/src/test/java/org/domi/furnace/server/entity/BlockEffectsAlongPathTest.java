// 1.21.8: 블록 효과는 move 가 아니라 applyEffectsFromBlocks 에서, 틱이 시작한 자리부터 지금 자리까지 지나온 칸을 모두 본다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Shape;
import org.junit.jupiter.api.Test;

class BlockEffectsAlongPathTest {

    private static final class Lvl extends BlockPlacementTest.TestLevel {}

    private static ItemEntity item(Lvl level, double x, double y, double z) {
        var e = new ItemEntity(level, level.nextEntityId());
        e.moveTo(x, y, z, 0, 0);
        level.addFreshEntity(e);
        return e;
    }

    private static boolean powered(Lvl level, Pos p) { return B.prop("powered").is(level.getBlockState(p)); }

    @Test
    void moveAloneDoesNothingToBlocks() {
        var level = new Lvl();
        Pos plate = new Pos(1, -60, 0);
        level.setBlock(plate, B.defaultState("minecraft:oak_pressure_plate"), 3);
        var e = item(level, 0.5, -60, 0.5);
        e.move(Entity.MOVER_SELF, 1.0, 0.0, 0.0);
        assertFalse(powered(level, plate));
        e.applyEffectsFromBlocks();
        assertTrue(powered(level, plate));
    }

    @Test
    void fastEntityTouchesEveryCellItPassed() {
        var level = new Lvl();
        level.setBlock(new Pos(3, -60, 0), B.defaultState("minecraft:powder_snow"), 2);
        var e = item(level, 0.5, -59.95, 0.5);
        e.setPos(6.5, -59.95, 0.5);
        e.applyEffectsFromBlocks();
        assertTrue(e.isInPowderSnow(), "한 틱에 지나친 가루눈도 닿은 것으로 친다");
    }

    @Test
    void recordedMovesAreSeenOnce() {
        var level = new Lvl();
        level.setBlock(new Pos(3, -60, 0), B.defaultState("minecraft:powder_snow"), 2);
        var e = item(level, 0.5, -59.95, 0.5);
        e.move(Entity.MOVER_SELF, 6.0, 0.0, 0.0);
        e.setOldPosAndRot();
        e.applyEffectsFromBlocks();
        assertTrue(e.isInPowderSnow());
        e.setIsInPowderSnow(false);
        e.applyEffectsFromBlocks();
        assertFalse(e.isInPowderSnow(), "적어 둔 이동은 한 번 쓰고 지운다");
    }

    private static List<Pos> cells(double fx, double fy, double fz, double tx, double ty, double tz, AABB box) {
        List<Pos> out = new ArrayList<>();
        BoxTraversal.forEach(fx, fy, fz, tx, ty, tz, box, (p, step) -> out.add(p));
        return out;
    }

    @Test
    void longMoveWalksThePathBeforeTheBody() {
        var box = new AABB(3.25, 0.0, 0.25, 3.75, 0.5, 0.75).deflate(1.0E-5F);
        List<Pos> out = new ArrayList<>();
        out = cells(0.5, 0.0, 0.5, 3.5, 0.0, 0.5, box);
        assertEquals(new Pos(1, 0, 0), out.get(0));
        assertEquals(new Pos(3, 0, 0), out.get(out.size() - 1));
        assertFalse(BoxTraversal.isLong(0, 0, 0, 0.99, 0, 0));
        assertTrue(BoxTraversal.isLong(0, 0, 0, 1.0, 0, 0));
    }

    /** 목록 없이 미리 보는 {@link BoxTraversal#onlyAir} 는 {@link BoxTraversal#forEach} 의 칸이 모두 공기일 때만, 그리고 그때는 꼭 참이다. */
    @Test
    void onlyAirAgreesWithTheCellList() {
        var level = new Lvl();
        var random = new java.util.Random(1213);
        int stone = B.defaultState("minecraft:stone");
        for (int i = 0; i < 60; i++) level.setBlock(new Pos(random.nextInt(24) - 12, random.nextInt(12) - 50, random.nextInt(24) - 12), stone, 2);
        int empty = 0, blocked = 0;
        for (int i = 0; i < 4000; i++) {
            double w = i % 4 == 0 ? 2.5 : 0.98, reach = i % 3 == 0 ? 30.0 : 4.0;
            double fx = random.nextDouble() * 24 - 12, fy = random.nextDouble() * 12 - 50, fz = random.nextDouble() * 24 - 12;
            double tx = fx + (random.nextDouble() - 0.5) * reach, ty = fy + (random.nextDouble() - 0.5) * reach, tz = fz + (random.nextDouble() - 0.5) * reach;
            if (i % 5 == 0) tx = fx;   // 한 축으로는 안 움직인 길
            if (!BoxTraversal.isLong(fx, fy, fz, tx, ty, tz)) continue;
            var box = new AABB(tx - w / 2, ty, tz - w / 2, tx + w / 2, ty + w, tz + w / 2).deflate(1.0E-5F);
            boolean air = true;
            for (Pos p : cells(fx, fy, fz, tx, ty, tz, box)) air &= B.isAir(level.getBlockState(p));
            assertEquals(air, BoxTraversal.onlyAir(level, fx, fy, fz, tx, ty, tz, box), "길 " + i);
            if (air) empty++;
            else blocked++;
        }
        assertTrue(empty > 200 && blocked > 200, empty + " / " + blocked);
    }

    @Test
    void shapesNarrowerThanACellNeedARealTouch() {
        var bb = new AABB(0.0, 0.5, 0.0, 0.5, 1.0, 0.5);
        var flat = new Shape(new double[] {0, 0.0, 0, 1, 0.25, 1});
        assertFalse(BoxTraversal.touches(bb, 0.25, 0.5, 0.25, 0.25, 0.5, 0.25, new Pos(0, 0, 0), flat));
        assertTrue(BoxTraversal.touches(new AABB(0.0, 0.2, 0.0, 0.5, 0.7, 0.5), 0.25, 0.2, 0.25, 0.25, 0.2, 0.25, new Pos(0, 0, 0), flat));
    }
}

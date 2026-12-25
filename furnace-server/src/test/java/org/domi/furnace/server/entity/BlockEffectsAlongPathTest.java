// 1.21.3: 블록 효과는 move 가 아니라 applyEffectsFromBlocks 에서, 틱이 시작한 자리부터 지금 자리까지 지나온 칸을 모두 본다.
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
        e.recordMovementThroughBlocks(0.5, -59.95, 0.5, 6.5, -59.95, 0.5);
        e.setPos(6.5, -59.95, 0.5);
        e.setOldPosAndRot();
        e.applyEffectsFromBlocks();
        assertTrue(e.isInPowderSnow());
        e.setIsInPowderSnow(false);
        e.applyEffectsFromBlocks();
        assertFalse(e.isInPowderSnow(), "적어 둔 이동은 한 번 쓰고 지운다");
    }

    @Test
    void longMoveWalksThePathBeforeTheBody() {
        var box = new AABB(3.25, 0.0, 0.25, 3.75, 0.5, 0.75).deflate(1.0E-5F);
        List<Pos> out = new ArrayList<>();
        BoxTraversal.cells(0.5, 0.0, 0.5, 3.5, 0.0, 0.5, box).forEach(out::add);
        assertEquals(new Pos(1, 0, 0), out.get(0));
        assertEquals(new Pos(3, 0, 0), out.get(out.size() - 1));
        assertFalse(BoxTraversal.isLong(0, 0, 0, 0.99, 0, 0));
        assertTrue(BoxTraversal.isLong(0, 0, 0, 1.0, 0, 0));
    }

    @Test
    void shapesNarrowerThanACellNeedARealTouch() {
        var bb = new AABB(0.0, 0.5, 0.0, 0.5, 1.0, 0.5);
        var flat = new Shape(new double[] {0, 0.0, 0, 1, 0.25, 1});
        assertFalse(BoxTraversal.touches(bb, 0.25, 0.5, 0.25, 0.25, 0.5, 0.25, new Pos(0, 0, 0), flat));
        assertTrue(BoxTraversal.touches(new AABB(0.0, 0.2, 0.0, 0.5, 0.7, 0.5), 0.25, 0.2, 0.25, 0.25, 0.2, 0.25, new Pos(0, 0, 0), flat));
    }
}

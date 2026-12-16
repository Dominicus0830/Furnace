package ca.spottedleaf.moonrise.patches.collisions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** moonrise CollisionUtil 상자 수학(2026-12-16) — 껍데기 없이 도는 부분. 블록 모양·레벨 읽기는 CollisionUtilShellTest. */
class CollisionUtilMathTest {

    static final AABB WALL = new AABB(2, 0, 0, 3, 1, 1);

    @Test
    void collideStopsAtTheFaceOnlyWhenOtherAxesOverlap() {
        AABB mover = new AABB(0, 0, 0, 1, 1, 1);
        assertEquals(1.0, CollisionUtil.collideX(WALL, mover, 3.0));
        assertEquals(-3.0, CollisionUtil.collideX(WALL, mover, -3.0));          // 멀어지는 쪽
        assertEquals(3.0, CollisionUtil.collideX(WALL, new AABB(0, 1, 0, 1, 2, 1), 3.0));   // 윗면에 닿기만 함
        assertEquals(3.0, CollisionUtil.collideX(WALL, new AABB(2.5, 0, 0, 3.5, 1, 1), 3.0));   // 이미 겹침
        assertEquals(0.0, CollisionUtil.collideY(new AABB(0, -1, 0, 1, 0, 1), mover, -0.5));
    }

    @Test
    void intersectNeedsMoreThanEpsilonOnEveryAxis() {
        assertFalse(CollisionUtil.voxelShapeIntersect(new AABB(0, 0, 0, 1, 1, 1), new AABB(1, 0, 0, 2, 1, 1)));
        assertTrue(CollisionUtil.voxelShapeIntersect(new AABB(0, 0, 0, 1, 1, 1), new AABB(0.999, 0, 0, 2, 1, 1)));
        assertTrue(CollisionUtil.isEmpty(new AABB(0, 0, 0, 1, 5.0E-8, 1)));
    }

    @Test
    void performAabbCollisionsGoesYThenLargerHorizontalAxisLast() {
        List<AABB> floorAndWall = List.of(new AABB(-5, -1, -5, 5, 0, 5), WALL);
        Vec3 v = CollisionUtil.performAABBCollisions(new Vec3(3.0, -2.0, 0.5), new AABB(0, 0.5, 0, 1, 1.5, 1), floorAndWall);
        assertEquals(-0.5, v.y);
        assertEquals(0.5, v.z);   // |x| > |z| 라 x 먼저: x 는 벽에, z 는 벽 옆을 지나 그대로
        assertEquals(1.0, v.x);
    }

    @Test
    void chunkBoxCoversTheWholeColumn() {
        AABB b = CollisionUtil.getBoxForChunk(1, -2);
        assertEquals(16 - 3.0E-7, b.minX);
        assertEquals(-32 + 16.0000003, b.maxZ);
        assertEquals(Double.NEGATIVE_INFINITY, b.minY);
    }
}

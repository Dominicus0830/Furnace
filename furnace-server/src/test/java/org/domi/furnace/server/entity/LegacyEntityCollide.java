// LEGACY-ORACLE since 7b2d6b77: Entity 이동 충돌(collideMove·collideBoundingBox·collectColliders·collideWithShapes, T-018 이전. 오르기만 1.20.1 바닐라 collide 로 다시 씀)
// 옮길 때 바꾼 것은 클래스 밖에서 돌게 하는 부분뿐이다: level.blockCollisions(e, box)·level.entityCollisions(self, box) → LegacyBlockCollisions 의 같은 이름(level 첫 인자)
// (그 커밋의 블록 수집 사본). 모양 목록 순서·충돌 계산은 그 커밋 그대로고, 오르기는 1.20.1 바닐라 Entity#collide 를 따른다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.LegacyBlockCollisions;
import org.domi.furnace.server.block.Shape;
import org.domi.furnace.server.identity.LegacyOracle;

@LegacyOracle(since = "7b2d6b77",
        copyOf = "Entity#collideMove, #collideBoundingBox, #collectColliders, #collideWithShapes, #collideAxis")
public final class LegacyEntityCollide {

    private LegacyEntityCollide() {}

    public static double[] collideMove(org.domi.furnace.server.block.ChunkLevel level, Rider self, AABB box, boolean onGround, float step,
                                       double dx, double dy, double dz) {
        // 엔티티 모양은 처음 이동 상자로 한 번만 모아 오르기 탐색에도 그대로 쓴다(바닐라 collide 의 var3)
        var entityShapes = LegacyBlockCollisions.entityCollisions(level, self, box.expandTowards(dx, dy, dz));
        double[] r = dx * dx + dy * dy + dz * dz == 0.0 ? new double[] {dx, dy, dz}
                : collideWithShapes(dx, dy, dz, box, collectColliders(level, self, entityShapes, box.expandTowards(dx, dy, dz)));
        boolean cx = dx != r[0], cy = dy != r[1], cz = dz != r[2];
        boolean below = cy && dy < 0.0;
        if (step > 0.0F && (below || onGround) && (cx || cz)) {
            double[] up = sweep(level, self, entityShapes, box, dx, step, dz);
            double[] lift = sweep(level, self, entityShapes, box.expandTowards(dx, 0.0, dz), 0.0, step, 0.0);
            if (lift[1] < step) {
                double[] over = sweep(level, self, entityShapes, box.move(lift[0], lift[1], lift[2]), dx, 0.0, dz);
                for (int i = 0; i < 3; i++) over[i] += lift[i];
                if (flat(over) > flat(up)) up = over;
            }
            if (flat(up) > flat(r)) {
                double[] down = sweep(level, self, entityShapes, box.move(up[0], up[1], up[2]), 0.0, -up[1] + dy, 0.0);
                return new double[] {up[0] + down[0], up[1] + down[1], up[2] + down[2]};
            }
        }
        return r;
    }

    private static double[] collideWith(org.domi.furnace.server.block.ChunkLevel level, Rider self, java.util.List<Shape> entityShapes, AABB box,
                                        double dx, double dy, double dz) {
        return collideWithShapes(dx, dy, dz, box, collectColliders(level, self, entityShapes, box.expandTowards(dx, dy, dz)));
    }

    /**
     * Entity.collideBoundingBox(self, movement, box, level, getEntityCollisions(self, box + movement)): 오르기 없이 엔티티·보더·블록 충돌만
     * (플레이어 겉날개 비행이 쓴다).
     */
    public static double[] collideBoundingBox(org.domi.furnace.server.block.ChunkLevel level, Rider self, AABB box, double dx, double dy, double dz) {
        AABB swept = box.expandTowards(dx, dy, dz);
        return collideWithShapes(dx, dy, dz, box, collectColliders(level, self, LegacyBlockCollisions.entityCollisions(level, self, swept), swept));
    }

    /** Entity.collectColliders(self, level, entityShapes, box): 엔티티 모양 → (self 가 보더 가까이면) 보더 모양 → 블록 모양, 이 순서. */
    static java.util.List<Shape> collectColliders(org.domi.furnace.server.block.ChunkLevel level, Rider self, java.util.List<Shape> entityShapes, AABB box) {
        Shape border = self == null ? null : level.borderCollision(self.x(), self.z(), box);
        var blocks = LegacyBlockCollisions.blockCollisions(level, self, box);
        if (entityShapes.isEmpty() && border == null) return blocks;
        java.util.List<Shape> out = new java.util.ArrayList<>(entityShapes.size() + 1 + blocks.size());
        out.addAll(entityShapes);
        if (border != null) out.add(border);
        out.addAll(blocks);
        return out;
    }

    private static double flat(double[] v) {
        return v[0] * v[0] + v[2] * v[2];
    }

    private static double[] sweep(org.domi.furnace.server.block.ChunkLevel level, Rider self, java.util.List<Shape> entityShapes, AABB box,
                                  double dx, double dy, double dz) {
        return collideWithShapes(dx, dy, dz, box, collectColliders(level, self, entityShapes, box.expandTowards(dx, dy, dz)));
    }

    /** Entity.collideWithShapes: y 먼저, 그다음 |x| < |z| 면 z·x, 아니면 x·z. */
    public static double[] collideWithShapes(double dx, double dy, double dz, AABB box, java.util.List<Shape> shapes) {
        if (shapes.isEmpty()) return new double[] {dx, dy, dz};
        if (dy != 0.0) {
            dy = collideAxis(1, box, shapes, dy);
            if (dy != 0.0) box = box.move(0.0, dy, 0.0);
        }
        boolean zFirst = Math.abs(dx) < Math.abs(dz);
        if (zFirst && dz != 0.0) {
            dz = collideAxis(2, box, shapes, dz);
            if (dz != 0.0) box = box.move(0.0, 0.0, dz);
        }
        if (dx != 0.0) {
            dx = collideAxis(0, box, shapes, dx);
            if (!zFirst && dx != 0.0) box = box.move(dx, 0.0, 0.0);
        }
        if (!zFirst && dz != 0.0) dz = collideAxis(2, box, shapes, dz);
        return new double[] {dx, dy, dz};
    }

    /** Shapes.collide(axis, box, shapes, d). */
    private static double collideAxis(int axis, AABB box, java.util.List<Shape> shapes, double d) {
        for (Shape s : shapes) {
            if (Math.abs(d) < 1.0E-7) return 0.0;
            d = s.collide(axis, box, d);
        }
        return d;
    }
}

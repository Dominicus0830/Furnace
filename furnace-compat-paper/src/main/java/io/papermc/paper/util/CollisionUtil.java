package io.papermc.paper.util;

import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockCollisions;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.domi.furnace.compat.nms.NmsChunks;
import org.domi.furnace.compat.nms.NmsShapes;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;

/**
 * Paper 충돌 도우미 — Paper 몸통(Entity#collide·CollisionGetter#noCollision·findSupportingBlock …)과 플러그인이 부르는 공개 정적 멤버(1.20.1 의 겉모양).
 * 설계 docs/compat/level-shim-roots-design-2026-12-16.md 4.2.
 * <ul>
 *   <li>상자 수학(isEmpty·voxelShapeIntersect·collide·offset/expand/cut·perform*Collisions·보더 판정)은 Paper 바이트코드를 그대로 옮겼다(12-05 완화 범위).</li>
 *   <li>모양 연산({@code addBoxesTo}·{@code addBoxesToIfIntersects})은 여기 없다 — 전체 껍데기가 Paper 몸통을 이 클래스에 합친다(BodyCopies.PAPER_PURE).
 *       손 코드는 {@link NmsShapes} 로 부른다.</li>
 *   <li>레벨을 읽는 셋(getCollisionsForBlocksOrWorldBorder·getEntityHardCollisions·getCollisions)은 서버 엔티티 이동이 쓰는 같은 충돌 수집
 *       ({@code ChunkInternals#blockCollisionsNow}·{@code entityCollidersNow})을 받아 Paper 와 같은 기준(1e-7 엄격 겹침·술어·checkOnly·보더·불러오지 않은 청크)으로
 *       거른다. 블록 문맥은 엔티티가 월드에 있을 때만 그 엔티티, 월드 밖 엔티티면 빈 문맥(서버 엔티티가 없다).</li>
 * </ul>
 * 목록 차례는 서버(바닐라 BlockCollisions·getEntities) 차례 — Paper 는 청크·구역 차례(결과 이동량·참거짓은 같다).
 */
public final class CollisionUtil {

    private CollisionUtil() {}

    public static final double COLLISION_EPSILON = 1.0E-7;

    // 구역이 블록마다 두 비트로 적어 두는 충돌 종류
    public static final long KNOWN_EMPTY_BLOCK = 0b00;
    public static final long KNOWN_FULL_BLOCK = 0b01;
    public static final long KNOWN_UNKNOWN_BLOCK = 0b10;
    public static final long KNOWN_SPECIAL_BLOCK = 0b11;

    /** 바닐라 충돌 탐색이 이웃 칸까지 보는 블록(한 칸을 넘는 모양·움직이는 피스톤). */
    public static boolean isSpecialCollidingBlock(net.minecraft.world.level.block.state.BlockBehaviour.BlockStateBase block) {
        return org.domi.furnace.compat.nms.NmsBlockStateFields.shapeExceedsCube(block) || block.getBlock() == net.minecraft.world.level.block.Blocks.MOVING_PISTON;
    }

    // ------------------------------------------------------------------ 상자 수학(Paper 그대로)

    public static boolean isEmpty(AABB aabb) {
        return isEmpty(aabb.minX, aabb.minY, aabb.minZ, aabb.maxX, aabb.maxY, aabb.maxZ);
    }

    public static boolean isEmpty(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        return (maxX - minX) < COLLISION_EPSILON || (maxY - minY) < COLLISION_EPSILON || (maxZ - minZ) < COLLISION_EPSILON;
    }

    /** 청크 기둥 상자(불러오지 않은 청크를 벽으로 볼 때) — 3e-7 넓힌 x·z, y 는 끝없이. */
    public static AABB getBoxForChunk(int chunkX, int chunkZ) {
        double x = (double) (chunkX << 4), z = (double) (chunkZ << 4);
        return new AABB(x - 3.0E-7, Double.NEGATIVE_INFINITY, z - 3.0E-7, x + 16.0000003, Double.POSITIVE_INFINITY, z + 16.0000003);
    }

    /** 두 상자가 세 축 모두 1e-7 넘게 겹치는가(닿기만 하면 아니다). */
    public static boolean voxelShapeIntersect(double minX1, double minY1, double minZ1, double maxX1, double maxY1, double maxZ1,
                                              double minX2, double minY2, double minZ2, double maxX2, double maxY2, double maxZ2) {
        return (minX1 - maxX2) < -COLLISION_EPSILON && (maxX1 - minX2) > COLLISION_EPSILON
                && (minY1 - maxY2) < -COLLISION_EPSILON && (maxY1 - minY2) > COLLISION_EPSILON
                && (minZ1 - maxZ2) < -COLLISION_EPSILON && (maxZ1 - minZ2) > COLLISION_EPSILON;
    }

    public static boolean voxelShapeIntersect(AABB box, double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        return voxelShapeIntersect(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, minX, minY, minZ, maxX, maxY, maxZ);
    }

    public static boolean voxelShapeIntersect(AABB box1, AABB box2) {
        return voxelShapeIntersect(box1.minX, box1.minY, box1.minZ, box1.maxX, box1.maxY, box1.maxZ, box2.minX, box2.minY, box2.minZ, box2.maxX, box2.maxY, box2.maxZ);
    }

    /** source 가 x 로 source_move 만큼 움직일 때 target 에 막혀 갈 수 있는 거리(다른 두 축이 1e-7 넘게 겹칠 때만, 이미 겹쳐 있으면 막지 않는다). */
    public static double collideX(AABB target, AABB source, double source_move) {
        if ((source.minY - target.maxY) < -COLLISION_EPSILON && (source.maxY - target.minY) > COLLISION_EPSILON
                && (source.minZ - target.maxZ) < -COLLISION_EPSILON && (source.maxZ - target.minZ) > COLLISION_EPSILON) {
            if (source_move >= 0.0) {
                double max_move = target.minX - source.maxX;
                if (max_move < -COLLISION_EPSILON) return source_move;
                return Math.min(max_move, source_move);
            } else {
                double max_move = target.maxX - source.minX;
                if (max_move > COLLISION_EPSILON) return source_move;
                return Math.max(max_move, source_move);
            }
        }
        return source_move;
    }

    public static double collideY(AABB target, AABB source, double source_move) {
        if ((source.minX - target.maxX) < -COLLISION_EPSILON && (source.maxX - target.minX) > COLLISION_EPSILON
                && (source.minZ - target.maxZ) < -COLLISION_EPSILON && (source.maxZ - target.minZ) > COLLISION_EPSILON) {
            if (source_move >= 0.0) {
                double max_move = target.minY - source.maxY;
                if (max_move < -COLLISION_EPSILON) return source_move;
                return Math.min(max_move, source_move);
            } else {
                double max_move = target.maxY - source.minY;
                if (max_move > COLLISION_EPSILON) return source_move;
                return Math.max(max_move, source_move);
            }
        }
        return source_move;
    }

    public static double collideZ(AABB target, AABB source, double source_move) {
        if ((source.minX - target.maxX) < -COLLISION_EPSILON && (source.maxX - target.minX) > COLLISION_EPSILON
                && (source.minY - target.maxY) < -COLLISION_EPSILON && (source.maxY - target.minY) > COLLISION_EPSILON) {
            if (source_move >= 0.0) {
                double max_move = target.minZ - source.maxZ;
                if (max_move < -COLLISION_EPSILON) return source_move;
                return Math.min(max_move, source_move);
            } else {
                double max_move = target.maxZ - source.minZ;
                if (max_move > COLLISION_EPSILON) return source_move;
                return Math.max(max_move, source_move);
            }
        }
        return source_move;
    }

    // ------------------------------------------------------------------ 상자 옮기기·넓히기·자르기(Paper 그대로)

    public static AABB offsetX(AABB box, double dx) { return new AABB(box.minX + dx, box.minY, box.minZ, box.maxX + dx, box.maxY, box.maxZ); }

    public static AABB offsetY(AABB box, double dy) { return new AABB(box.minX, box.minY + dy, box.minZ, box.maxX, box.maxY + dy, box.maxZ); }

    public static AABB offsetZ(AABB box, double dz) { return new AABB(box.minX, box.minY, box.minZ + dz, box.maxX, box.maxY, box.maxZ + dz); }

    public static AABB expandRight(AABB box, double dx) { return new AABB(box.minX, box.minY, box.minZ, box.maxX + dx, box.maxY, box.maxZ); }

    public static AABB expandLeft(AABB box, double dx) { return new AABB(box.minX - dx, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ); }

    public static AABB expandUpwards(AABB box, double dy) { return new AABB(box.minX, box.minY, box.minZ, box.maxX, box.maxY + dy, box.maxZ); }

    public static AABB expandDownwards(AABB box, double dy) { return new AABB(box.minX, box.minY - dy, box.minZ, box.maxX, box.maxY, box.maxZ); }

    public static AABB expandForwards(AABB box, double dz) { return new AABB(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ + dz); }

    public static AABB expandBackwards(AABB box, double dz) { return new AABB(box.minX, box.minY, box.minZ - dz, box.maxX, box.maxY, box.maxZ); }

    public static AABB cutRight(AABB box, double dx) { return new AABB(box.maxX, box.minY, box.minZ, box.maxX + dx, box.maxY, box.maxZ); }

    public static AABB cutLeft(AABB box, double dx) { return new AABB(box.minX + dx, box.minY, box.minZ, box.minX, box.maxY, box.maxZ); }

    public static AABB cutUpwards(AABB box, double dy) { return new AABB(box.minX, box.maxY, box.minZ, box.maxX, box.maxY + dy, box.maxZ); }

    public static AABB cutDownwards(AABB box, double dy) { return new AABB(box.minX, box.minY + dy, box.minZ, box.maxX, box.minY, box.maxZ); }

    public static AABB cutForwards(AABB box, double dz) { return new AABB(box.minX, box.minY, box.maxZ, box.maxX, box.maxY, box.maxZ + dz); }

    public static AABB cutBackwards(AABB box, double dz) { return new AABB(box.minX, box.minY, box.minZ + dz, box.maxX, box.maxY, box.minZ); }

    // ------------------------------------------------------------------ 이동 충돌(Paper 그대로 — 축 차례 Y, 그다음 |x|<|z| 면 Z·X 아니면 X·Z)

    public static double performCollisionsX(AABB currentBoundingBox, double value, List<AABB> potentialCollisions) {
        for (int i = 0, len = potentialCollisions.size(); i < len; ++i) value = collideX(potentialCollisions.get(i), currentBoundingBox, value);
        return value;
    }

    public static double performCollisionsY(AABB currentBoundingBox, double value, List<AABB> potentialCollisions) {
        for (int i = 0, len = potentialCollisions.size(); i < len; ++i) value = collideY(potentialCollisions.get(i), currentBoundingBox, value);
        return value;
    }

    public static double performCollisionsZ(AABB currentBoundingBox, double value, List<AABB> potentialCollisions) {
        for (int i = 0, len = potentialCollisions.size(); i < len; ++i) value = collideZ(potentialCollisions.get(i), currentBoundingBox, value);
        return value;
    }

    public static Vec3 performCollisions(Vec3 moveVector, AABB axisalignedbb, List<AABB> potentialCollisions) {
        double x = moveVector.x, y = moveVector.y, z = moveVector.z;
        if (y != 0.0) {
            y = performCollisionsY(axisalignedbb, y, potentialCollisions);
            if (y != 0.0) axisalignedbb = offsetY(axisalignedbb, y);
        }
        boolean xSmaller = Math.abs(x) < Math.abs(z);
        if (xSmaller && z != 0.0) {
            z = performCollisionsZ(axisalignedbb, z, potentialCollisions);
            if (z != 0.0) axisalignedbb = offsetZ(axisalignedbb, z);
        }
        if (x != 0.0) {
            x = performCollisionsX(axisalignedbb, x, potentialCollisions);
            if (!xSmaller && x != 0.0) axisalignedbb = offsetX(axisalignedbb, x);
        }
        if (!xSmaller && z != 0.0) z = performCollisionsZ(axisalignedbb, z, potentialCollisions);
        return new Vec3(x, y, z);
    }

    // ------------------------------------------------------------------ 월드 보더(Paper 그대로)

    public static boolean isAlmostCollidingOnBorder(WorldBorder worldborder, AABB boundingBox) {
        return isAlmostCollidingOnBorder(worldborder, boundingBox.minX, boundingBox.maxX, boundingBox.minZ, boundingBox.maxZ);
    }

    /** 상자가 보더 선에 닿아 있는가: 1e-7 넓히면 보더 안과 겹치고, 1e-7 좁히면 겹치지 않는다. */
    public static boolean isAlmostCollidingOnBorder(WorldBorder worldborder, double boxMinX, double boxMaxX, double boxMinZ, double boxMaxZ) {
        double borderMinX = worldborder.getMinX();
        double borderMaxX = worldborder.getMaxX();
        double borderMinZ = worldborder.getMinZ();
        double borderMaxZ = worldborder.getMaxZ();
        double ni = Double.NEGATIVE_INFINITY, pi = Double.POSITIVE_INFINITY;
        return !voxelShapeIntersect(boxMinX + COLLISION_EPSILON, ni, boxMinZ + COLLISION_EPSILON, boxMaxX - COLLISION_EPSILON, pi, boxMaxZ - COLLISION_EPSILON,
                        borderMinX, ni, borderMinZ, borderMaxX, pi, borderMaxZ)
                && voxelShapeIntersect(boxMinX - COLLISION_EPSILON, ni, boxMinZ - COLLISION_EPSILON, boxMaxX + COLLISION_EPSILON, pi, boxMaxZ + COLLISION_EPSILON,
                        borderMinX, ni, borderMinZ, borderMaxX, pi, borderMaxZ);
    }

    public static boolean isCollidingWithBorderEdge(WorldBorder worldborder, AABB boundingBox) {
        return isCollidingWithBorderEdge(worldborder, boundingBox.minX, boundingBox.maxX, boundingBox.minZ, boundingBox.maxZ);
    }

    /** 상자가 1e-7 좁힌 보더 밖으로 나가는가. */
    public static boolean isCollidingWithBorderEdge(WorldBorder worldborder, double boxMinX, double boxMaxX, double boxMinZ, double boxMaxZ) {
        double borderMinX = worldborder.getMinX() + COLLISION_EPSILON;
        double borderMaxX = worldborder.getMaxX() - COLLISION_EPSILON;
        double borderMinZ = worldborder.getMinZ() + COLLISION_EPSILON;
        double borderMaxZ = worldborder.getMaxZ() - COLLISION_EPSILON;
        return boxMinX < borderMinX || boxMaxX > borderMaxX || boxMinZ < borderMinZ || boxMaxZ > borderMaxZ;
    }

    // ------------------------------------------------------------------ 레벨 읽기(서버 충돌 수집 → Paper 기준으로 거르기)

    /** 블록 문맥·엔티티 충돌의 서버 엔티티 손잡이 — 월드 밖 엔티티는 서버 엔티티가 없어 null(빈 문맥). */
    private static org.domi.furnace.api.entity.Entity serverHandle(Entity entity) {
        if (entity == null) return null;
        var h = entity.getBukkitEntity().furnaceHandle();
        return h instanceof org.domi.furnace.compat.nms.DetachedEntityHandle ? null : h;
    }

    /**
     * 상자와 겹치는 블록 충돌 상자와, checkBorder 이고 상자가 보더 선에 닿으면 보더 모양의 상자를 into 에 넣는다. 술어는 겹치는 블록에만 묻는다. checkOnly 면
     * 첫 충돌에서 참을 돌려준다(into 는 null 이어도 된다). 불러오지 않은 청크는 collidesWithUnloaded 면 그 청크 기둥 상자, 아니면 건너뛴다(loadChunks 는 그
     * 자리에서 청크를 불러오지 못해 UnsupportedNmsCall). 무엇이든 넣었으면 참.
     */
    public static boolean getCollisionsForBlocksOrWorldBorder(CollisionGetter getter, Entity entity, AABB aabb, List<AABB> into, boolean loadChunks,
                                                              boolean collidesWithUnloaded, boolean checkBorder, boolean checkOnly,
                                                              BiPredicate<BlockState, BlockPos> predicate) {
        boolean[] hit = {false};
        if (checkBorder && isAlmostCollidingOnBorder(getter.getWorldBorder(), aabb)) {
            if (checkOnly) return true;
            NmsShapes.addBoxes(getter.getWorldBorder().getCollisionShape(), into);
            hit[0] = true;
        }
        if (!(getter instanceof Level world)) return regionCollisions(getter, entity, aabb, into, checkOnly, predicate) || hit[0];
        boolean[] stop = {false};
        var unloaded = new it.unimi.dsi.fastutil.longs.LongArrayList(0);
        NmsChunks.bridge().blockCollisionsNow(world.getWorld().furnaceHandle(), serverHandle(entity),
                new double[] {aabb.minX, aabb.minY, aabb.minZ, aabb.maxX, aabb.maxY, aabb.maxZ}, (x, y, z, state, boxes) -> {
                    boolean asked = predicate == null;
                    for (int i = 0; i < boxes.length; i += 6) {
                        if (!voxelShapeIntersect(aabb, boxes[i], boxes[i + 1], boxes[i + 2], boxes[i + 3], boxes[i + 4], boxes[i + 5])
                                || isEmpty(boxes[i], boxes[i + 1], boxes[i + 2], boxes[i + 3], boxes[i + 4], boxes[i + 5])) continue;
                        if (!asked && !predicate.test(Block.stateById(state), new BlockPos(x, y, z))) return true;
                        asked = true;
                        hit[0] = true;
                        if (checkOnly) {
                            stop[0] = true;
                            return false;
                        }
                        into.add(new AABB(boxes[i], boxes[i + 1], boxes[i + 2], boxes[i + 3], boxes[i + 4], boxes[i + 5]));
                    }
                    return true;
                }, unloaded::add);
        if (stop[0]) return true;
        if (!unloaded.isEmpty()) {
            if (loadChunks) {
                throw new UnsupportedNmsCall("CollisionUtil#getCollisions(loadChunks)", "Furnace cannot load a chunk synchronously from a collision query");
            }
            if (collidesWithUnloaded) {
                if (checkOnly) return true;
                for (int i = 0; i < unloaded.size(); i++) {
                    long key = unloaded.getLong(i);
                    into.add(getBoxForChunk((int) key, (int) (key >>> 32)));
                }
                return true;
            }
        }
        return hit[0];
    }

    /** 월드가 아닌 읽기(청크 생성 구역·길 찾기 구역): 바닐라 블록 충돌 반복자가 준 모양을 상자로 푼다. */
    private static boolean regionCollisions(CollisionGetter getter, Entity entity, AABB aabb, List<AABB> into, boolean checkOnly,
                                            BiPredicate<BlockState, BlockPos> predicate) {
        var found = new BlockCollisions<Boolean>(getter, entity, aabb, false, (pos, shape) -> {
            boolean any = false;
            double[] b = shape.furnaceBoxes();
            for (int i = 0; i < b.length; i += 6) {
                if (!voxelShapeIntersect(aabb, b[i], b[i + 1], b[i + 2], b[i + 3], b[i + 4], b[i + 5]) || isEmpty(b[i], b[i + 1], b[i + 2], b[i + 3], b[i + 4], b[i + 5])) continue;
                if (!any && predicate != null && !predicate.test(getter.getBlockState(pos), pos)) return false;
                any = true;
                if (checkOnly) return true;
                into.add(new AABB(b[i], b[i + 1], b[i + 2], b[i + 3], b[i + 4], b[i + 5]));
            }
            return any;
        });
        boolean any = false;
        while (found.hasNext()) {
            any |= found.next();
            if (any && checkOnly) return true;
        }
        return any;
    }

    /**
     * 상자(1e-7 좁힘)와 겹치는 엔티티 가운데 entity 와 부딪히는 것(관전자 아님, entity 가 없으면 canBeCollidedWith, 아니면 entity.canCollideWith)이고 술어를 통과한 것의
     * 충돌 상자. checkOnly 면 첫 것에서 참. 넣었으면 참. 빈 상자나 엔티티를 읽을 수 없는 곳이면 거짓.
     */
    public static boolean getEntityHardCollisions(CollisionGetter getter, Entity entity, AABB aabb, List<AABB> into, boolean checkOnly, Predicate<Entity> predicate) {
        if (isEmpty(aabb) || !(getter instanceof Level world)) return false;
        AABB q = new AABB(aabb.minX + COLLISION_EPSILON, aabb.minY + COLLISION_EPSILON, aabb.minZ + COLLISION_EPSILON,
                aabb.maxX - COLLISION_EPSILON, aabb.maxY - COLLISION_EPSILON, aabb.maxZ - COLLISION_EPSILON);   // inflate(-ε) — 생성자가 min·max 를 정렬하는 것까지 같다
        int before = into == null ? 0 : into.size();
        boolean stopped = furnaceHardCollidingEntities(world, entity, q, other -> {
            if (predicate != null && !predicate.test(other)) return false;
            if (checkOnly) return true;
            into.add(other.getBoundingBox());
            return false;
        });
        return stopped || !checkOnly && into.size() > before;
    }

    /** 호환 모듈 전용: 상자와 겹치는, entity 가 뚫지 못하는 엔티티마다 부른다(참을 돌려주면 멈추고 참). 차례는 서버 차례. */
    public static boolean furnaceHardCollidingEntities(Level world, Entity entity, AABB box, Predicate<Entity> each) {
        for (var handle : NmsChunks.bridge().entityCollidersNow(world.getWorld().furnaceHandle(), serverHandle(entity),
                new double[] {box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ})) {
            Entity other = ((org.bukkit.craftbukkit.entity.CraftEntity) org.domi.furnace.compat.paper.Compat.entity(handle)).getHandle();
            if (other != entity && each.test(other)) return true;
        }
        return false;
    }

    /** 블록·보더 다음 엔티티. checkOnly 면 앞쪽이 참이면 엔티티는 보지 않는다. */
    public static boolean getCollisions(CollisionGetter world, Entity entity, AABB aabb, List<AABB> into, boolean loadChunks, boolean collidesWithUnloadedChunks,
                                        boolean checkBorder, boolean checkOnly, BiPredicate<BlockState, BlockPos> blockPredicate, Predicate<Entity> entityPredicate) {
        if (checkOnly) {
            return getCollisionsForBlocksOrWorldBorder(world, entity, aabb, into, loadChunks, collidesWithUnloadedChunks, checkBorder, true, blockPredicate)
                    || getEntityHardCollisions(world, entity, aabb, into, true, entityPredicate);
        }
        return getCollisionsForBlocksOrWorldBorder(world, entity, aabb, into, loadChunks, collidesWithUnloadedChunks, checkBorder, false, blockPredicate)
                | getEntityHardCollisions(world, entity, aabb, into, false, entityPredicate);
    }
}

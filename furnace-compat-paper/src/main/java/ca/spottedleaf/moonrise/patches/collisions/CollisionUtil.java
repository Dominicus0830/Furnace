package ca.spottedleaf.moonrise.patches.collisions;

import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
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
 * Paper(Moonrise) 충돌 도우미 — Paper 몸통(Entity#collide·Level#noCollision·findSupportingBlock·isUnobstructed·Spider#tick …)이 부르는 공개 정적 멤버.
 * 설계 docs/compat/level-shim-roots-design-2026-12-16.md 4.2.
 * <ul>
 *   <li>상자 수학(isEmpty·voxelShapeIntersect·collide·offset/expand/cut·perform*Collisions·isCollidingWithBorder)은 Paper 1.21.1 바이트코드를 그대로 옮겼다(12-05 완화 범위).</li>
 *   <li>모양 격자 연산(collideX/Y/Z(VoxelShape)·voxelShapeIntersectNoEmpty)은 Paper 가 Moonrise 가 VoxelShape 에 더한 캐시로 푸는 것을 바닐라 격자(getCoords·칸 채움)와
 *       바닐라 {@code VoxelShape#collide} 로 같은 값을 낸다 — 전체 껍데기가 있어야 한다(축소 빌드의 상자 목록 모양은 UnsupportedNmsCall).</li>
 *   <li>레벨을 읽는 셋(getCollisionsForBlocksOrWorldBorder·getEntityHardCollisions·getCollisions)은 서버 엔티티 이동이 쓰는 같은 충돌 수집({@code ChunkInternals#blockCollisionsNow}·
 *       {@code entityCollidersNow})을 받아 Paper 와 같은 기준(1e-7 엄격 겹침·술어·CHECK_ONLY·보더·불러오지 않은 청크)으로 거른다. 블록 문맥은 엔티티가 월드에 있으면 그 서버 엔티티,
 *       월드 밖 엔티티면 빈 문맥(서버 엔티티가 없다).</li>
 * </ul>
 * 목록 차례는 서버(바닐라 BlockCollisions·getEntities) 차례 — Paper 는 청크·구역 차례(결과 이동량·참거짓은 같다).
 */
public final class CollisionUtil {

    private CollisionUtil() {}

    public static final double COLLISION_EPSILON = 1.0E-7;
    public static final it.unimi.dsi.fastutil.doubles.DoubleArrayList ZERO_ONE = it.unimi.dsi.fastutil.doubles.DoubleArrayList.wrap(new double[] {0.0, 1.0});

    public static final int COLLISION_FLAG_LOAD_CHUNKS = 1 << 0;
    public static final int COLLISION_FLAG_COLLIDE_WITH_UNLOADED_CHUNKS = 1 << 1;
    public static final int COLLISION_FLAG_CHECK_BORDER = 1 << 2;
    public static final int COLLISION_FLAG_CHECK_ONLY = 1 << 3;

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

    // ------------------------------------------------------------------ 모양 격자(바닐라 격자로 같은 값)

    /** coords[i] <= value 인 가장 큰 i(없으면 start-1) — Paper findFloor 그대로(이진 탐색, [start, end] 범위). */
    private static int findFloor(it.unimi.dsi.fastutil.doubles.DoubleList coords, double value, int start, int end) {
        do {
            int middle = (start + end) >>> 1;
            double middleVal = coords.getDouble(middle);
            if (value < middleVal) end = middle - 1;
            else start = middle + 1;
        } while (start <= end);
        return start - 1;
    }

    /**
     * 비지 않은 모양의 채운 칸 가운데 box 와 세 축 모두 1e-7 넘게 겹치는 것이 있는가(Paper 판정 — 칸 범위는 box 를 1e-7 좁혀 찾는다).
     * 바닐라 격자의 좌표 목록(getCoords — 옮긴 모양은 옮긴 좌표)과 칸 채움으로 같은 칸을 본다.
     */
    public static boolean voxelShapeIntersectNoEmpty(VoxelShape voxel, AABB aabb) {
        if (voxel.isEmpty()) return false;
        if (voxel.shape == null) throw new UnsupportedNmsCall("CollisionUtil#voxelShapeIntersectNoEmpty", "needs the full shells (vanilla shape grid)");
        var cx = voxel.getCoords(Direction.Axis.X);
        var cy = voxel.getCoords(Direction.Axis.Y);
        var cz = voxel.getCoords(Direction.Axis.Z);
        int sizeX = cx.size() - 1, sizeY = cy.size() - 1, sizeZ = cz.size() - 1;
        int minX = Math.max(0, findFloor(cx, aabb.minX + COLLISION_EPSILON, 0, sizeX));
        if (minX >= sizeX) return false;
        int maxX = Math.min(sizeX, findFloor(cx, aabb.maxX - COLLISION_EPSILON, minX, sizeX) + 1);
        if (minX >= maxX) return false;
        int minY = Math.max(0, findFloor(cy, aabb.minY + COLLISION_EPSILON, 0, sizeY));
        if (minY >= sizeY) return false;
        int maxY = Math.min(sizeY, findFloor(cy, aabb.maxY - COLLISION_EPSILON, minY, sizeY) + 1);
        if (minY >= maxY) return false;
        int minZ = Math.max(0, findFloor(cz, aabb.minZ + COLLISION_EPSILON, 0, sizeZ));
        if (minZ >= sizeZ) return false;
        int maxZ = Math.min(sizeZ, findFloor(cz, aabb.maxZ - COLLISION_EPSILON, minZ, sizeZ) + 1);
        if (minZ >= maxZ) return false;
        for (int x = minX; x < maxX; x++) {
            for (int y = minY; y < maxY; y++) {
                for (int z = minZ; z < maxZ; z++) {
                    if (voxel.shape.isFull(x, y, z)) return true;
                }
            }
        }
        return false;
    }

    /** 모양에 막혀 x 로 갈 수 있는 거리 — 바닐라 {@code VoxelShape#collide}(Paper 의 캐시 판과 같은 값; 이동량이 1e-7 미만이면 바닐라는 0). */
    public static double collideX(VoxelShape shape, AABB source, double source_move) {
        return NmsShapes.collide(shape, Direction.Axis.X, source, source_move);
    }

    public static double collideY(VoxelShape shape, AABB source, double source_move) {
        return NmsShapes.collide(shape, Direction.Axis.Y, source, source_move);
    }

    public static double collideZ(VoxelShape shape, AABB source, double source_move) {
        return NmsShapes.collide(shape, Direction.Axis.Z, source, source_move);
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

    public static double performAABBCollisionsX(AABB currentBoundingBox, double value, List<AABB> potentialCollisions) {
        for (int i = 0, len = potentialCollisions.size(); i < len; ++i) {
            if (Math.abs(value) < COLLISION_EPSILON) return 0.0;
            value = collideX(potentialCollisions.get(i), currentBoundingBox, value);
        }
        return value;
    }

    public static double performAABBCollisionsY(AABB currentBoundingBox, double value, List<AABB> potentialCollisions) {
        for (int i = 0, len = potentialCollisions.size(); i < len; ++i) {
            if (Math.abs(value) < COLLISION_EPSILON) return 0.0;
            value = collideY(potentialCollisions.get(i), currentBoundingBox, value);
        }
        return value;
    }

    public static double performAABBCollisionsZ(AABB currentBoundingBox, double value, List<AABB> potentialCollisions) {
        for (int i = 0, len = potentialCollisions.size(); i < len; ++i) {
            if (Math.abs(value) < COLLISION_EPSILON) return 0.0;
            value = collideZ(potentialCollisions.get(i), currentBoundingBox, value);
        }
        return value;
    }

    public static double performVoxelCollisionsX(AABB currentBoundingBox, double value, List<VoxelShape> potentialCollisions) {
        for (int i = 0, len = potentialCollisions.size(); i < len; ++i) {
            if (Math.abs(value) < COLLISION_EPSILON) return 0.0;
            value = collideX(potentialCollisions.get(i), currentBoundingBox, value);
        }
        return value;
    }

    public static double performVoxelCollisionsY(AABB currentBoundingBox, double value, List<VoxelShape> potentialCollisions) {
        for (int i = 0, len = potentialCollisions.size(); i < len; ++i) {
            if (Math.abs(value) < COLLISION_EPSILON) return 0.0;
            value = collideY(potentialCollisions.get(i), currentBoundingBox, value);
        }
        return value;
    }

    public static double performVoxelCollisionsZ(AABB currentBoundingBox, double value, List<VoxelShape> potentialCollisions) {
        for (int i = 0, len = potentialCollisions.size(); i < len; ++i) {
            if (Math.abs(value) < COLLISION_EPSILON) return 0.0;
            value = collideZ(potentialCollisions.get(i), currentBoundingBox, value);
        }
        return value;
    }

    public static Vec3 performVoxelCollisions(Vec3 moveVector, AABB axisalignedbb, List<VoxelShape> potentialCollisions) {
        double x = moveVector.x, y = moveVector.y, z = moveVector.z;
        if (y != 0.0) {
            y = performVoxelCollisionsY(axisalignedbb, y, potentialCollisions);
            if (y != 0.0) axisalignedbb = offsetY(axisalignedbb, y);
        }
        boolean xSmaller = Math.abs(x) < Math.abs(z);
        if (xSmaller && z != 0.0) {
            z = performVoxelCollisionsZ(axisalignedbb, z, potentialCollisions);
            if (z != 0.0) axisalignedbb = offsetZ(axisalignedbb, z);
        }
        if (x != 0.0) {
            x = performVoxelCollisionsX(axisalignedbb, x, potentialCollisions);
            if (!xSmaller && x != 0.0) axisalignedbb = offsetX(axisalignedbb, x);
        }
        if (!xSmaller && z != 0.0) z = performVoxelCollisionsZ(axisalignedbb, z, potentialCollisions);
        return new Vec3(x, y, z);
    }

    public static Vec3 performAABBCollisions(Vec3 moveVector, AABB axisalignedbb, List<AABB> potentialCollisions) {
        double x = moveVector.x, y = moveVector.y, z = moveVector.z;
        if (y != 0.0) {
            y = performAABBCollisionsY(axisalignedbb, y, potentialCollisions);
            if (y != 0.0) axisalignedbb = offsetY(axisalignedbb, y);
        }
        boolean xSmaller = Math.abs(x) < Math.abs(z);
        if (xSmaller && z != 0.0) {
            z = performAABBCollisionsZ(axisalignedbb, z, potentialCollisions);
            if (z != 0.0) axisalignedbb = offsetZ(axisalignedbb, z);
        }
        if (x != 0.0) {
            x = performAABBCollisionsX(axisalignedbb, x, potentialCollisions);
            if (!xSmaller && x != 0.0) axisalignedbb = offsetX(axisalignedbb, x);
        }
        if (!xSmaller && z != 0.0) z = performAABBCollisionsZ(axisalignedbb, z, potentialCollisions);
        return new Vec3(x, y, z);
    }

    public static Vec3 performCollisions(Vec3 moveVector, AABB axisalignedbb, List<VoxelShape> voxels, List<AABB> aabbs) {
        if (voxels.isEmpty()) return performAABBCollisions(moveVector, axisalignedbb, aabbs);
        double x = moveVector.x, y = moveVector.y, z = moveVector.z;
        if (y != 0.0) {
            y = performAABBCollisionsY(axisalignedbb, y, aabbs);
            y = performVoxelCollisionsY(axisalignedbb, y, voxels);
            if (y != 0.0) axisalignedbb = offsetY(axisalignedbb, y);
        }
        boolean xSmaller = Math.abs(x) < Math.abs(z);
        if (xSmaller && z != 0.0) {
            z = performAABBCollisionsZ(axisalignedbb, z, aabbs);
            z = performVoxelCollisionsZ(axisalignedbb, z, voxels);
            if (z != 0.0) axisalignedbb = offsetZ(axisalignedbb, z);
        }
        if (x != 0.0) {
            x = performAABBCollisionsX(axisalignedbb, x, aabbs);
            x = performVoxelCollisionsX(axisalignedbb, x, voxels);
            if (!xSmaller && x != 0.0) axisalignedbb = offsetX(axisalignedbb, x);
        }
        if (!xSmaller && z != 0.0) {
            z = performAABBCollisionsZ(axisalignedbb, z, aabbs);
            z = performVoxelCollisionsZ(axisalignedbb, z, voxels);
        }
        return new Vec3(x, y, z);
    }

    // ------------------------------------------------------------------ 월드 보더(Paper 그대로)

    public static boolean isCollidingWithBorder(WorldBorder worldborder, AABB boundingBox) {
        return isCollidingWithBorder(worldborder, boundingBox.minX, boundingBox.maxX, boundingBox.minZ, boundingBox.maxZ);
    }

    /** 상자가 정수로 넓힌 보더 기둥 밖으로 1e-7 넘게 나가는가. */
    public static boolean isCollidingWithBorder(WorldBorder worldborder, double boxMinX, double boxMaxX, double boxMinZ, double boxMaxZ) {
        double borderMinX = Math.floor(worldborder.getMinX());
        double borderMaxX = Math.ceil(worldborder.getMaxX());
        double borderMinZ = Math.floor(worldborder.getMinZ());
        double borderMaxZ = Math.ceil(worldborder.getMaxZ());
        return (borderMinX - boxMinX) > COLLISION_EPSILON || (borderMaxX - boxMaxX) < -COLLISION_EPSILON
                || (borderMinZ - boxMinZ) > COLLISION_EPSILON || (borderMaxZ - boxMaxZ) < -COLLISION_EPSILON;
    }

    // ------------------------------------------------------------------ 레벨 읽기(서버 충돌 수집 → Paper 기준으로 거르기)

    /** 블록 문맥·엔티티 충돌의 서버 엔티티 손잡이 — 월드 밖 엔티티는 서버 엔티티가 없어 null(빈 문맥). */
    private static org.domi.furnace.api.entity.Entity serverHandle(Entity entity) {
        if (entity == null) return null;
        var h = entity.getBukkitEntity().furnaceHandle();
        return h instanceof org.domi.furnace.compat.nms.DetachedEntityHandle ? null : h;
    }

    /**
     * 상자와 겹치는 블록 충돌 모양(한 상자 모양은 aabbs, 나머지는 voxels)과, CHECK_BORDER 이고 엔티티가 보더 가까이 안에 있으며 상자가 보더 밖으로 나가면 보더 모양(voxels).
     * 술어는 겹치는 블록에만 묻는다. CHECK_ONLY 면 첫 충돌에서 참을 돌려준다. 불러오지 않은 청크는 COLLIDE_WITH_UNLOADED_CHUNKS 면 그 청크 기둥 상자(aabbs), 아니면 건너뛴다
     * (LOAD_CHUNKS 는 그 자리에서 청크를 불러오지 못해 UnsupportedNmsCall). 무엇이든 넣었으면 참.
     */
    public static boolean getCollisionsForBlocksOrWorldBorder(Level world, Entity entity, AABB aabb, List<VoxelShape> intoVoxel, List<AABB> intoAABB,
                                                              int collisionFlags, BiPredicate<BlockState, BlockPos> predicate) {
        boolean checkOnly = (collisionFlags & COLLISION_FLAG_CHECK_ONLY) != 0;
        boolean ret = false;
        if ((collisionFlags & COLLISION_FLAG_CHECK_BORDER) != 0) {
            WorldBorder worldBorder = world.getWorldBorder();
            if (isCollidingWithBorder(worldBorder, aabb) && entity != null && worldBorder.isInsideCloseToBorder(entity, aabb)) {
                if (checkOnly) return true;
                intoVoxel.add(worldBorder.getCollisionShape());
                ret = true;
            }
        }
        boolean[] hit = {ret};
        boolean[] stop = {false};
        var unloaded = new it.unimi.dsi.fastutil.longs.LongArrayList(0);
        NmsChunks.bridge().blockCollisionsNow(world.getWorld().furnaceHandle(), serverHandle(entity),
                new double[] {aabb.minX, aabb.minY, aabb.minZ, aabb.maxX, aabb.maxY, aabb.maxZ}, (x, y, z, state, boxes) -> {
                    if (boxes.length == 0) return true;
                    if (boxes.length == 6) {   // 한 상자 모양(Paper getSingleAABBRepresentation)
                        AABB box = new AABB(boxes[0], boxes[1], boxes[2], boxes[3], boxes[4], boxes[5]);
                        if (!voxelShapeIntersect(aabb, box)) return true;
                        if (predicate != null && !predicate.test(Block.stateById(state), new BlockPos(x, y, z))) return true;
                        hit[0] = true;
                        if (checkOnly) {
                            stop[0] = true;
                            return false;
                        }
                        intoAABB.add(box);
                        return true;
                    }
                    VoxelShape shape = VoxelShape.furnaceOf(boxes);
                    if (!voxelShapeIntersectNoEmpty(shape, aabb)) return true;
                    if (predicate != null && !predicate.test(Block.stateById(state), new BlockPos(x, y, z))) return true;
                    hit[0] = true;
                    if (checkOnly) {
                        stop[0] = true;
                        return false;
                    }
                    intoVoxel.add(shape);
                    return true;
                }, unloaded::add);
        if (!unloaded.isEmpty()) {
            if ((collisionFlags & COLLISION_FLAG_LOAD_CHUNKS) != 0) {
                throw new UnsupportedNmsCall("CollisionUtil#getCollisions(LOAD_CHUNKS)", "Furnace cannot load a chunk synchronously from a collision query");
            }
            if ((collisionFlags & COLLISION_FLAG_COLLIDE_WITH_UNLOADED_CHUNKS) != 0) {
                if (checkOnly) return true;
                for (int i = 0; i < unloaded.size(); i++) {
                    long key = unloaded.getLong(i);
                    intoAABB.add(getBoxForChunk((int) key, (int) (key >>> 32)));
                }
                return true;
            }
        }
        return stop[0] || hit[0];
    }

    /**
     * 상자(1e-7 좁힘)와 겹치는 엔티티 가운데 entity 와 부딪히는 것(관전자 아님, entity 가 없으면 canBeCollidedWith, 아니면 entity.canCollideWith)이고 술어를 통과한 것의
     * 충돌 상자. CHECK_ONLY 면 첫 것에서 참. 넣었으면 참.
     */
    public static boolean getEntityHardCollisions(Level world, Entity entity, AABB aabb, List<AABB> into, int collisionFlags, Predicate<Entity> predicate) {
        boolean checkOnly = (collisionFlags & COLLISION_FLAG_CHECK_ONLY) != 0;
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

    /** 블록·보더 다음 엔티티. CHECK_ONLY 면 앞쪽이 참이면 엔티티는 보지 않는다. */
    public static boolean getCollisions(Level world, Entity entity, AABB aabb, List<VoxelShape> intoVoxel, List<AABB> intoAABB, int collisionFlags,
                                        BiPredicate<BlockState, BlockPos> blockPredicate, Predicate<Entity> entityPredicate) {
        if ((collisionFlags & COLLISION_FLAG_CHECK_ONLY) != 0) {
            return getCollisionsForBlocksOrWorldBorder(world, entity, aabb, intoVoxel, intoAABB, collisionFlags, blockPredicate)
                    || getEntityHardCollisions(world, entity, aabb, intoAABB, collisionFlags, entityPredicate);
        }
        return getCollisionsForBlocksOrWorldBorder(world, entity, aabb, intoVoxel, intoAABB, collisionFlags, blockPredicate)
                | getEntityHardCollisions(world, entity, aabb, intoAABB, collisionFlags, entityPredicate);
    }
}

// 바닐라 WalkNodeEvaluator: 걷는 몹의 노드 평가 — 시작 칸 찾기, 이웃(4방+대각) 만들기, 올라가기/떨어지기/물/울타리 판정, 칸 종류 계산.
package org.domi.furnace.server.entity.ai.navigation;

import java.util.EnumSet;
import java.util.Set;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockBehaviors;
import org.domi.furnace.server.block.BlockSetType;
import org.domi.furnace.server.block.Fluids;
import org.domi.furnace.server.block.Pathfinding;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Prop;
import org.domi.furnace.server.entity.AABB;
import org.domi.furnace.server.entity.Mob;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.pathfinder.WalkNodeEvaluator")
public class WalkNodeEvaluator extends NodeEvaluator {
    public static final double SPACE_BETWEEN_WALL_POSTS = 0.5;
    private static final double DEFAULT_MOB_JUMP_HEIGHT = 1.125;
    /** Direction.Plane.HORIZONTAL 순서: 북, 동, 남, 서. */
    private static final int[] DX = {0, 1, 0, -1}, DZ = {-1, 0, 1, 0};
    private static final int NORTH = 0, EAST = 1, SOUTH = 2, WEST = 3;
    private static final Prop OPEN = B.prop("open");

    @Override
    public void prepare(org.domi.furnace.server.block.ChunkLevel level, Mob mob) {
        super.prepare(level, mob);
        mob.onPathfindingStart();   // eqa.prepare: 길찾기 앞 훅(스니퍼의 물 비용)
    }

    @Override
    public void done() {
        mob.onPathfindingDone();   // eqa.done: 캐시를 비우기 전에 부른다
        super.done();
    }

    @Override
    public Node getStart() {
        int y = mob.blockY();
        int bx = floor(mob.x()), bz = floor(mob.z());
        int state = level.getBlockState(new Pos(bx, y, bz));
        if (!canStandOnFluid(BlockBehaviors.of(state).getFluidState(state))) {
            if (canFloat() && mob.isInWater()) {
                while (true) {
                    if (!B.is(state, "minecraft:water") && !Fluids.isWaterSource(BlockBehaviors.of(state).getFluidState(state))) {
                        y--;
                        break;
                    }
                    state = level.getBlockState(new Pos(bx, ++y, bz));
                }
            } else if (mob.onGround()) {
                y = floor(mob.y() + 0.5);
            } else {
                Pos p = mob.blockPosition();
                for (int s = level.getBlockState(p); (B.isAir(s) || Pathfinding.isPathfindable(s, Pathfinding.LAND)) && p.y() > level.minBuildHeight(); s = level.getBlockState(p)) {
                    p = p.below();
                }
                y = p.y() + 1;
            }
        } else {
            while (canStandOnFluid(BlockBehaviors.of(state).getFluidState(state))) {
                state = level.getBlockState(new Pos(bx, ++y, bz));
            }
            y--;
        }
        Pos mobPos = mob.blockPosition();
        if (!canStartAt(new Pos(mobPos.x(), y, mobPos.z()))) {
            AABB bb = mob.boundingBox();
            Pos[] corners = {new Pos(floor(bb.minX()), y, floor(bb.minZ())), new Pos(floor(bb.minX()), y, floor(bb.maxZ())),
                    new Pos(floor(bb.maxX()), y, floor(bb.minZ())), new Pos(floor(bb.maxX()), y, floor(bb.maxZ()))};
            for (Pos c : corners) if (canStartAt(c)) return getStartNode(c);
        }
        return getStartNode(new Pos(mobPos.x(), y, mobPos.z()));
    }

    protected boolean canStandOnFluid(int fluid) { return mob.canStandOnFluid(fluid); }

    protected Node getStartNode(Pos pos) {
        Node n = getNode(pos);
        n.type = getCachedPathType(n.x, n.y, n.z);
        n.costMalus = mob.getPathfindingMalus(n.type);
        return n;
    }

    protected boolean canStartAt(Pos pos) {
        PathType t = getCachedPathType(pos.x(), pos.y(), pos.z());
        return t != PathType.OPEN && mob.getPathfindingMalus(t) >= 0.0F;
    }

    @Override
    public Target getTarget(double x, double y, double z) { return getTargetNodeAt(x, y, z); }

    @Override
    public int getNeighbors(Node[] out, Node node) {
        int count = 0;
        int maxYStep = 0;
        PathType above = getCachedPathType(node.x, node.y + 1, node.z);
        PathType here = getCachedPathType(node.x, node.y, node.z);
        if (mob.getPathfindingMalus(above) >= 0.0F && here != PathType.STICKY_HONEY) {
            maxYStep = (int) Math.floor(Math.max(1.0F, mob.maxUpStep()));
        }
        double floor = floorLevel(node.x, node.y, node.z);
        Node south = findAcceptedNode(node.x, node.y, node.z + 1, maxYStep, floor, SOUTH, here);
        if (isNeighborValid(south, node)) out[count++] = south;
        Node west = findAcceptedNode(node.x - 1, node.y, node.z, maxYStep, floor, WEST, here);
        if (isNeighborValid(west, node)) out[count++] = west;
        Node east = findAcceptedNode(node.x + 1, node.y, node.z, maxYStep, floor, EAST, here);
        if (isNeighborValid(east, node)) out[count++] = east;
        Node north = findAcceptedNode(node.x, node.y, node.z - 1, maxYStep, floor, NORTH, here);
        if (isNeighborValid(north, node)) out[count++] = north;
        // 대각은 갈 수 없어도 늘 만든다(노드 비용이 바뀌는 부수 효과까지 바닐라와 같게)
        Node nw = findAcceptedNode(node.x - 1, node.y, node.z - 1, maxYStep, floor, NORTH, here);
        if (isDiagonalValid(node, west, north, nw)) out[count++] = nw;
        Node ne = findAcceptedNode(node.x + 1, node.y, node.z - 1, maxYStep, floor, NORTH, here);
        if (isDiagonalValid(node, east, north, ne)) out[count++] = ne;
        Node sw = findAcceptedNode(node.x - 1, node.y, node.z + 1, maxYStep, floor, SOUTH, here);
        if (isDiagonalValid(node, west, south, sw)) out[count++] = sw;
        Node se = findAcceptedNode(node.x + 1, node.y, node.z + 1, maxYStep, floor, SOUTH, here);
        if (isDiagonalValid(node, east, south, se)) out[count++] = se;
        return count;
    }

    protected boolean isNeighborValid(Node n, Node from) { return n != null && !n.closed && (n.costMalus >= 0.0F || from.costMalus < 0.0F); }

    protected boolean isDiagonalValid(Node from, Node a, Node b, Node diag) {
        if (diag == null || b == null || a == null || diag.closed || b.y > from.y || a.y > from.y) return false;
        if (a.type == PathType.WALKABLE_DOOR || b.type == PathType.WALKABLE_DOOR || diag.type == PathType.WALKABLE_DOOR) return false;
        boolean fence = b.type == PathType.FENCE && a.type == PathType.FENCE && mob.bbWidth() < 0.5;
        return diag.costMalus >= 0.0F && (b.y < from.y || b.costMalus >= 0.0F || fence) && (a.y < from.y || a.costMalus >= 0.0F || fence);
    }

    private static boolean doesBlockHavePartialCollision(PathType t) { return t == PathType.FENCE || t == PathType.DOOR_WOOD_CLOSED || t == PathType.DOOR_IRON_CLOSED; }

    private boolean canReachWithoutCollision(Node node) {
        AABB bb = mob.boundingBox();
        double vx = node.x - mob.x() + bb.getXsize() / 2.0, vy = node.y - mob.y() + bb.getYsize() / 2.0, vz = node.z - mob.z() + bb.getZsize() / 2.0;
        double size = (bb.getXsize() + bb.getYsize() + bb.getZsize()) / 3.0;
        int n = (int) Math.ceil(Math.sqrt(vx * vx + vy * vy + vz * vz) / size);
        double s = 1.0F / n;
        vx *= s;
        vy *= s;
        vz *= s;
        for (int i = 1; i <= n; i++) {
            bb = bb.move(vx, vy, vz);
            if (hasCollisions(bb)) return false;
        }
        return true;
    }

    /** getFloorLevel 을 탐색 동안 칸마다 한 번만. */
    protected final double floorLevel(int x, int y, int z) {
        PathScratch s = scratch();
        int cell = s.cell(new Pos(x, y, z).asLong());
        double f = s.floor(cell);
        if (Double.isNaN(f)) s.floor(cell, f = getFloorLevel(new Pos(x, y, z)));
        return f;
    }

    protected double getFloorLevel(Pos pos) {
        return (canFloat() || isAmphibious()) && Fluids.isWater(level.getFluidState(pos)) ? pos.y() + 0.5 : getFloorLevel(level, pos);
    }

    public static double getFloorLevel(org.domi.furnace.server.block.ChunkLevel level, Pos pos) {
        Pos below = pos.below();
        int s = level.getBlockState(below);
        return below.y() + BlockBehaviors.of(s).getCollisionShape(s, level, below, org.domi.furnace.server.block.CollisionContext.EMPTY).maxY();
    }

    protected boolean isAmphibious() { return false; }

    protected Node findAcceptedNode(int x, int y, int z, int maxYStep, double nodeFloorLevel, int dir, PathType pathTypeOfCurrent) {
        Node result = null;
        double floor = floorLevel(x, y, z);
        if (floor - nodeFloorLevel > getMobJumpHeight()) return null;
        PathType type = getCachedPathType(x, y, z);
        float malus = mob.getPathfindingMalus(type);
        if (malus >= 0.0F) result = getNodeAndUpdateCostToMax(x, y, z, type, malus);
        if (doesBlockHavePartialCollision(pathTypeOfCurrent) && result != null && result.costMalus >= 0.0F && !canReachWithoutCollision(result)) result = null;
        if (type != PathType.WALKABLE && (!isAmphibious() || type != PathType.WATER)) {
            if ((result == null || result.costMalus < 0.0F) && maxYStep > 0 && (type != PathType.FENCE || canWalkOverFences())
                    && type != PathType.UNPASSABLE_RAIL && type != PathType.TRAPDOOR && type != PathType.POWDER_SNOW) {
                result = findAcceptedNode(x, y + 1, z, maxYStep - 1, nodeFloorLevel, dir, pathTypeOfCurrent);
                if (result != null && (result.type == PathType.OPEN || result.type == PathType.WALKABLE) && mob.bbWidth() < 1.0F && jumpCollides(result, x, y, z, dir)) result = null;
            }
            if (!isAmphibious() && type == PathType.WATER && !canFloat()) {
                if (getCachedPathType(x, y - 1, z) != PathType.WATER) return result;
                while (y > level.minBuildHeight()) {
                    type = getCachedPathType(x, --y, z);
                    if (type != PathType.WATER) return result;
                    result = getNodeAndUpdateCostToMax(x, y, z, type, mob.getPathfindingMalus(type));
                }
            }
            if (type == PathType.OPEN) {
                int fallen = 0, top = y;
                while (type == PathType.OPEN) {
                    if (--y < level.minBuildHeight()) return getBlockedNode(x, top, z);
                    if (fallen++ >= mob.getMaxFallDistance()) return getBlockedNode(x, y, z);
                    type = getCachedPathType(x, y, z);
                    malus = mob.getPathfindingMalus(type);
                    if (type != PathType.OPEN && malus >= 0.0F) {
                        result = getNodeAndUpdateCostToMax(x, y, z, type, malus);
                        break;
                    }
                    if (malus < 0.0F) return getBlockedNode(x, y, z);
                }
            }
            if (doesBlockHavePartialCollision(type) && result == null) result = getClosedNode(x, y, z, type);
        }
        return result;
    }

    /** 한 칸 올라선 자리 위로 뛰는 동안 몸이 걸리는가. */
    private boolean jumpCollides(Node up, int x, int y, int z, int dir) {
        double cx = x - (dir < 0 ? 0 : DX[dir]) + 0.5, cz = z - (dir < 0 ? 0 : DZ[dir]) + 0.5;   // 위·아래(dir < 0)는 걸음 폭이 0
        double half = mob.bbWidth() / 2.0;
        return hasCollisions(new AABB(cx - half, floorLevel(floor(cx), y + 1, floor(cz)) + 0.001, cz - half,
                cx + half, mob.bbHeight() + floorLevel(up.x, up.y, up.z) - 0.002, cz + half));
    }

    private double getMobJumpHeight() { return Math.max(DEFAULT_MOB_JUMP_HEIGHT, mob.maxUpStep()); }

    private Node getNodeAndUpdateCostToMax(int x, int y, int z, PathType type, float malus) {
        Node n = getNode(x, y, z);
        n.type = type;
        n.costMalus = Math.max(n.costMalus, malus);
        return n;
    }

    private Node getBlockedNode(int x, int y, int z) {
        Node n = getNode(x, y, z);
        n.type = PathType.BLOCKED;
        n.costMalus = -1.0F;
        return n;
    }

    private Node getClosedNode(int x, int y, int z, PathType type) {
        Node n = getNode(x, y, z);
        n.closed = true;
        n.type = type;
        n.costMalus = type.malus();
        return n;
    }

    /** 바닐라 noCollision(mob, box) — PathNavigationRegion 위라 엔티티 충돌은 없고 블록(mob 문맥)·월드 보더만 본다. */
    private boolean hasCollisions(AABB box) { return scratch().collisions.computeIfAbsent(box, b -> !level.noCollisionIgnoringEntities(mob, b)); }

    @Override
    public PathType getPathTypeOfMob(PathfindingContext ctx, int x, int y, int z, Mob mob) {
        int types = typesWithinMobBB(ctx, x, y, z);
        if ((types & 1 << PathType.FENCE.ordinal()) != 0) return PathType.FENCE;
        if ((types & 1 << PathType.UNPASSABLE_RAIL.ordinal()) != 0) return PathType.UNPASSABLE_RAIL;
        PathType best = worstType(types, mob);
        return entityWidth <= 1 && best != PathType.OPEN && mob.getPathfindingMalus(best) == 0.0F && getPathType(ctx, x, y, z) == PathType.OPEN ? PathType.OPEN : best;
    }

    /** 모인 종류 가운데 못 가는 것(음수)이 있으면 그것, 없으면 비용이 가장 큰 것(같으면 뒤의 것). */
    static PathType worstType(int types, Mob mob) {
        PathType best = PathType.BLOCKED;
        float bestMalus = mob.getPathfindingMalus(best);
        for (int left = types; left != 0; left &= left - 1) {   // EnumSet 과 같은 차례(선언 순서)
            PathType t = TYPES[Integer.numberOfTrailingZeros(left)];
            float malus = mob.getPathfindingMalus(t);
            if (malus < 0.0F) return t;
            if (malus >= bestMalus) {
                best = t;
                bestMalus = malus;
            }
        }
        return best;
    }

    public Set<PathType> getPathTypeWithinMobBB(PathfindingContext ctx, int x, int y, int z) {
        EnumSet<PathType> set = EnumSet.noneOf(PathType.class);
        for (int left = typesWithinMobBB(ctx, x, y, z); left != 0; left &= left - 1) set.add(TYPES[Integer.numberOfTrailingZeros(left)]);
        return set;
    }

    private static final PathType[] TYPES = PathType.values();

    /** getPathTypeWithinMobBB 를 종류 번호의 비트로. */
    final int typesWithinMobBB(PathfindingContext ctx, int x, int y, int z) {
        int set = 0;
        Pos mobPos = mob.blockPosition();
        boolean doors = canPassDoors();
        for (int dx = 0; dx < entityWidth; dx++) {
            for (int dy = 0; dy < entityHeight; dy++) {
                for (int dz = 0; dz < entityDepth; dz++) {
                    int px = dx + x, py = dy + y, pz = dz + z;
                    PathType t = getPathType(ctx, px, py, pz);
                    if (t == PathType.DOOR_WOOD_CLOSED && canOpenDoors() && doors) t = PathType.WALKABLE_DOOR;
                    if (t == PathType.DOOR_OPEN && !doors) t = PathType.BLOCKED;
                    if (t == PathType.RAIL && getPathType(ctx, mobPos.x(), mobPos.y(), mobPos.z()) != PathType.RAIL
                            && getPathType(ctx, mobPos.x(), mobPos.y() - 1, mobPos.z()) != PathType.RAIL) {
                        t = PathType.UNPASSABLE_RAIL;
                    }
                    set |= 1 << t.ordinal();
                }
            }
        }
        return set;
    }

    @Override
    public PathType getPathType(PathfindingContext ctx, int x, int y, int z) { return getPathTypeStatic(ctx, new Pos(x, y, z)); }

    public static PathType getPathTypeStatic(PathfindingContext ctx, Pos pos) {
        int x = pos.x(), y = pos.y(), z = pos.z();
        PathType t = ctx.getPathTypeFromState(x, y, z);
        if (t == PathType.OPEN && y >= ctx.level().minBuildHeight() + 1) {
            return switch (ctx.getPathTypeFromState(x, y - 1, z)) {
                case OPEN, WATER, LAVA, WALKABLE -> PathType.OPEN;
                case DAMAGE_FIRE -> PathType.DAMAGE_FIRE;
                case DAMAGE_OTHER -> PathType.DAMAGE_OTHER;
                case STICKY_HONEY -> PathType.STICKY_HONEY;
                case POWDER_SNOW -> PathType.DANGER_POWDER_SNOW;
                case DAMAGE_CAUTIOUS -> PathType.DAMAGE_CAUTIOUS;
                default -> checkNeighbourBlocks(ctx, x, y, z, PathType.WALKABLE);
            };
        }
        return t;
    }

    private static final java.util.function.IntPredicate DANGEROUS = s -> dangerOfState(s) != null;

    public static PathType checkNeighbourBlocks(PathfindingContext ctx, int x, int y, int z, PathType def) {
        if (!ctx.level().maybeDangerousAround(x, y, z, DANGEROUS)) return def;   // 둘레 구역에 그런 블록이 하나도 없다(대부분) — 24칸을 읽지 않는다
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx != 0 || dz != 0) {
                        PathType t = dangerOfState(ctx.getBlockState(x + dx, y + dy, z + dz));
                        if (t != null) return t;
                    }
                }
            }
        }
        return def;
    }

    /** 옆에 있을 때의 위험(없으면 null). 칸 종류가 아니라 블록과 유체로 정한다 — 물에 잠긴 울타리도 WATER_BORDER. 상태별로 한 번만 계산해 둔다. */
    private static PathType dangerOfState(int s) {
        byte[] m = dangerMemo;
        if (m == null) dangerMemo = m = new byte[B.BLOCKS.stateCount()];
        if (s < 0 || s >= m.length) return computeDangerOfState(s);
        byte b = m[s];
        if (b == 0) {
            PathType t = computeDangerOfState(s);
            m[s] = b = (byte) (t == null ? -1 : t.ordinal() + 1);
        }
        return b < 0 ? null : TYPES[b - 1];
    }

    /** {@link #dangerOfState} 의 기억: 0 = 아직 모름, -1 = 위험 없음, 나머지는 종류 번호 + 1. */
    private static volatile byte[] dangerMemo;

    private static PathType computeDangerOfState(int s) {
        if (B.is(s, "minecraft:cactus") || B.is(s, "minecraft:sweet_berry_bush")) return PathType.DANGER_OTHER;
        if (isBurningBlock(s)) return PathType.DANGER_FIRE;
        if (Fluids.isWater(BlockBehaviors.of(s).getFluidState(s))) return PathType.WATER_BORDER;
        return B.is(s, "minecraft:wither_rose") || B.is(s, "minecraft:pointed_dripstone") ? PathType.DAMAGE_CAUTIOUS : null;
    }

    /** WalkNodeEvaluator.getBlockPathTypeRaw(level, pos): 칸 하나의 블록으로 정해지는 종류. */
    public static PathType getPathTypeFromState(PathfindingContext ctx, Pos pos) { return ctx.getPathTypeFromState(pos.x(), pos.y(), pos.z()); }

    /**
     * 결과는 블록 상태 하나로만 정해진다(태그·유체·LAND 길찾기 가능 여부 모두 상태의 성질) — 상태별로 한 번만 계산해 둔다.
     * 바닐라 PathTypeCache 와 같은 목적(칸마다 문자열 태그 조회 13번을 배열 한 번으로). 여러 region 스레드가 같은 값을 써도 무해하다.
     */
    private static volatile PathType[] stateMemo;

    static PathType pathTypeOfState(int s) {
        PathType[] m = stateMemo;
        if (m == null) stateMemo = m = new PathType[B.BLOCKS.stateCount()];
        if (s < 0 || s >= m.length) return computePathTypeOfState(s);
        PathType t = m[s];
        if (t == null) m[s] = t = computePathTypeOfState(s);
        return t;
    }

    private static PathType computePathTypeOfState(int s) {
        if (B.isAir(s)) return PathType.OPEN;
        if (B.isTag(s, "minecraft:trapdoors") || B.is(s, "minecraft:lily_pad") || B.is(s, "minecraft:big_dripleaf")) return PathType.TRAPDOOR;
        if (B.is(s, "minecraft:powder_snow")) return PathType.POWDER_SNOW;
        if (B.is(s, "minecraft:cactus") || B.is(s, "minecraft:sweet_berry_bush")) return PathType.DAMAGE_OTHER;
        if (B.is(s, "minecraft:honey_block")) return PathType.STICKY_HONEY;
        if (B.is(s, "minecraft:cocoa")) return PathType.COCOA;
        if (B.is(s, "minecraft:wither_rose") || B.is(s, "minecraft:pointed_dripstone")) return PathType.DAMAGE_CAUTIOUS;
        int fluid = BlockBehaviors.of(s).getFluidState(s);
        if (Fluids.isLava(fluid)) return PathType.LAVA;
        if (isBurningBlock(s)) return PathType.DAMAGE_FIRE;
        if (B.isTag(s, "minecraft:doors")) {
            if (OPEN.is(s)) return PathType.DOOR_OPEN;
            return BlockSetType.of(B.block(s)).canOpenByHand() ? PathType.DOOR_WOOD_CLOSED : PathType.DOOR_IRON_CLOSED;
        }
        if (B.isTag(s, "minecraft:rails")) return PathType.RAIL;
        if (B.isTag(s, "minecraft:leaves")) return PathType.LEAVES;
        if (B.isTag(s, "minecraft:fences") || B.isTag(s, "minecraft:walls") || B.isTag(s, "minecraft:fence_gates") && !OPEN.is(s)) return PathType.FENCE;
        if (!Pathfinding.isPathfindable(s, Pathfinding.LAND)) return PathType.BLOCKED;
        return Fluids.isWater(fluid) ? PathType.WATER : PathType.OPEN;
    }

    /** NodeEvaluator.isBurningBlock: 불 태그, 용암, 마그마 블록, 켜진 모닥불, 용암 가마솥. */
    public static boolean isBurningBlock(int s) {
        return B.isTag(s, "minecraft:fire") || B.is(s, "minecraft:lava") || B.is(s, "minecraft:magma_block")
                || B.isTag(s, "minecraft:campfires") && B.prop("lit").is(s) || B.is(s, "minecraft:lava_cauldron");
    }

    private static int floor(double v) { return (int) Math.floor(v); }
}

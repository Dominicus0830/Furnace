// 바닐라 NetherPortalBlock: 틀이 깨지거나 같은 축 이웃이 지옥문이 아니게 되면 무너진다. 무작위 틱으로 좀비 피글린을 낳는다.
// 안에 든 엔티티를 오버월드 ↔ 네더로 보낸다(좌표 비 = 원천/목적 coordinateScale, 목적에서 가까운 지옥문을 찾거나 만든다).
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockBehavior;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.BlockUtil;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Prop;
import org.domi.furnace.server.block.RandomSource;
import org.domi.furnace.server.entity.Relative;
import org.domi.furnace.server.entity.TeleportTransition;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.Mob;
import org.domi.furnace.server.entity.spawn.SpawnPlacements;
import org.domi.furnace.server.entity.spawn.SpawnReason;
import org.domi.furnace.server.entity.Portal;
import org.domi.furnace.server.entity.PortalTravel;
import org.domi.furnace.server.entity.Traveler;
import org.domi.furnace.server.world.DimensionType;

@VanillaPort("net.minecraft.world.level.block.NetherPortalBlock")
public class NetherPortalBlock extends BlockBehavior implements Portal {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(NetherPortalBlock.class);
    private static final Prop AXIS = B.prop("axis");
    public static final String OVERWORLD = "minecraft:overworld", NETHER = "minecraft:the_nether";

    public NetherPortalBlock(int block) { super(block); }

    @Override
    public void randomTick(int state, BlockLevel level, Pos pos, RandomSource random) {
        if (level.game().bool(org.domi.furnace.server.config.game.GameKeys.PIGMEN_PORTAL_SPAWNS) && level.dimensionType().natural() && level.gameRule("doMobSpawning")
                && random.nextInt(2000) < level.difficulty() && level.anyPlayerCloseEnoughForSpawning(pos)) {
            // 바닐라: 지옥문 맨 아래 칸(지옥문이 아닌 첫 칸)이 스폰 가능한 바닥이면 그 위에 STRUCTURE 로 좀비 피글린을 낳고 포털 쿨다운을 건다.
            Pos p = pos;
            while (B.is(level.getBlockState(p), block)) p = p.below();
            if (level instanceof ChunkLevel cl
                    && SpawnPlacements.isValidSpawn(level.getBlockState(p), cl, p, "minecraft:zombified_piglin")
                    && org.domi.furnace.server.entity.spawn.ChunkMobLimit.hasRoom(cl, "minecraft:zombified_piglin", p.x(), p.z())) {
                // EntityType.spawn(level, pos, STRUCTURE): 내려놓기 없음 → 무작위 방향 → finalizeSpawn → 소리 → 탈것째 추가. 쿨다운은 몹과 그 탈것에
                Mob mob = cl.spawnMob("minecraft:zombified_piglin", p.above(), false, false, SpawnReason.STRUCTURE, "NETHER_PORTAL");
                if (mob != null) {
                    mob.setPortalCooldown();
                    if (mob.vehicle() instanceof Entity ride) ride.setPortalCooldown();
                    mob.fromNetherPortal = true;   // Paper: 포털이 낳은 좀비 피글린
                    if (level.game().bool(org.domi.furnace.server.config.game.GameKeys.NERF_PORTAL_PIGMEN)) mob.aware = false;
                }
            }
        }
    }

    @Override
    public int updateShape(int state, int dir, int neighborState, BlockLevel level, Pos pos, Pos neighborPos) {
        int dirAxis = Dir.axis(dir);
        int axis = axis(state);
        boolean otherHorizontal = axis != dirAxis && dirAxis != Dir.AXIS_Y;
        return !otherHorizontal && !B.is(neighborState, block) && !new PortalShape(level, pos, axis).isComplete()
                ? B.defaultState("air") : super.updateShape(state, dir, neighborState, level, pos, neighborPos);
    }

    private static int axis(int state) { return "x".equals(AXIS.valueName(state)) ? Dir.AXIS_X : Dir.AXIS_Z; }

    private boolean isPortal(int state) { return B.is(state, block); }

    /** entityInside: 포털을 쓸 수 있으면 안에 있다고 표시(플레이어는 Region 이 따로 본다). */
    @Override
    public void entityInside(int state, BlockLevel level, Pos pos, Entity entity) {
        if (entity.canUsePortal(false) && level.gameEvents().entityPortalEnter(entity, pos, org.domi.furnace.server.plugin.GameEvents.PORTAL_NETHER)) {
            entity.setAsInsidePortal(this, pos);
        }
    }

    /** getPortalTransitionTime: 플레이어만 기다린다 — 엔티티는 0. */
    @Override
    public int getPortalTransitionTime(ChunkLevel level, Entity entity) { return 0; }

    /** 플레이어: max(0, 무적이면 playersNetherPortalCreativeDelay, 아니면 playersNetherPortalDefaultDelay). */
    @Override
    public int getPlayerTransitionTime(ChunkLevel level, boolean invulnerable) {
        return Math.max(0, level.gameRuleInt(invulnerable ? "playersNetherPortalCreativeDelay" : "playersNetherPortalDefaultDelay"));
    }

    /**
     * getPortalDestination 의 원천 쪽: 목적 차원(네더면 오버월드, 아니면 네더), 좌표 비를 적용해 보더 안으로 자른 출구 좌표, 원천 포털
     * 사각형 안의 상대 위치. 목적 쪽(complete)에서 가까운 지옥문을 찾고, 없으면 원천 축으로 만든다.
     */
    @Override
    public PortalTravel prepareTravel(ChunkLevel level, Traveler t, Pos pos) { return prepareTravel(level, t, pos, targetDimension(level)); }

    /** 이 레벨의 지옥문이 보내는 차원: 네더 종류의 월드면 오버월드, 그 밖은 네더. */
    public static String targetDimension(ChunkLevel level) {
        return NETHER.equals(level.dimension()) || level.dimensionType().sameLevel(DimensionType.NETHER) ? OVERWORLD : NETHER;
    }

    /** 목적 차원을 정한 판(EntityPortalReadyEvent 가 바꾼 월드). */
    public PortalTravel prepareTravel(ChunkLevel level, Traveler t, Pos pos, String key) {
        DimensionType to = level.dimensionTypeOf(key);
        if (to == null) return null;
        double scale = DimensionType.teleportationScale(level.dimensionType(), to);
        Pos exit = level.clampToBorderOf(key, t.x() * scale, t.y(), t.z() * scale);   // 목적 레벨의 보더(getPortalDestination)
        // 원천 포털: getDimensionTransitionFromExit 의 entity.level().getBlockState(entryPos)
        int entry = level.getBlockState(pos);
        final int srcAxis;
        final double[] rel;
        if (isPortal(entry)) {
            srcAxis = axis(entry);
            BlockUtil.FoundRectangle r = BlockUtil.getLargestRectangleAround(pos, srcAxis, 21, Dir.AXIS_Y, 21, p -> level.getBlockState(p) == entry);
            rel = PortalShape.getRelativePosition(r, srcAxis, t.x(), t.y(), t.z(), t.width(), t.height());
            // Entity.getRelativePortalPosition 재정의: 산 것·수레·배는 깊이 0
            if (t.resetPortalDepth()) rel[2] = 0.0;
        } else {
            srcAxis = Dir.AXIS_X;
            rel = new double[] {0.5, 0.0, 0.0};
        }
        int createAxis = isPortal(entry) ? axis(entry) : Dir.AXIS_X;
        var game = level.gameOf(key);
        // Paper: 이벤트의 도착 자리는 보더 안으로 자른 칸(회전 0)
        return plan(level, t, new PortalTravel.Exit(key, exit.x(), exit.y(), exit.z(), 0.0F, 0.0F, PortalForcer.searchRadius(game, to), true,
                PortalForcer.creationRadius(game)), exit, srcAxis, rel, createAxis);
    }

    /** 도착 자리 at(찾기·만들기의 가운데 칸 exit)로 가는 계획. 이벤트가 값을 바꾸면 새 월드의 보더로 다시 잘라 만든다(Paper getPortalDestination). */
    private PortalTravel plan(ChunkLevel level, Traveler t, PortalTravel.Exit at, Pos exit, int srcAxis, double[] rel, int createAxis) {
        int search = at.searchRadius() + 21;   // 찾은 지옥문의 사각형(최대 21)까지
        return new PortalTravel(at.dimension(), exit.x(), exit.z(), search, at.canCreate() ? PortalForcer.createRadius(at.creationRadius()) : 0, target -> {
            Pos found = PortalForcer.findClosestPortalPosition(target, exit, at.searchRadius());
            BlockUtil.FoundRectangle rect;
            if (found != null) {
                int st = target.getBlockState(found);
                rect = BlockUtil.getLargestRectangleAround(found, axis(st), 21, Dir.AXIS_Y, 21, p -> target.getBlockState(p) == st);
            } else if (!at.canCreate()) {
                return null;   // Paper: 새로 만들지 말라고 했다
            } else {
                rect = PortalForcer.createPortal(target, exit, createAxis, t.entity(), at.creationRadius());
                if (rect == null) {
                    LOG.error("Unable to create a portal, likely target out of worldborder");
                    return null;
                }
            }
            return transition(target, rect, srcAxis, rel, t, found);
        }, at, to -> plan(level, t, to, level.clampToBorderOf(to.dimension(), to.x(), to.y(), to.z()), srcAxis, rel, createAxis));
    }

    /** createDimensionTransition: 출구 사각형 안의 같은 상대 위치, 축이 다르면 90도 더 돌린다(속도는 상대 축 ROTATE_DELTA 가 돌린다), 충돌 없는 자리로 민다. */
    private TeleportTransition transition(ChunkLevel target, BlockUtil.FoundRectangle rect, int srcAxis, double[] rel, Traveler t, Pos found) {
        Pos min = rect.minCorner();
        int exitState = target.getBlockState(min);
        int exitAxis = isPortal(exitState) ? axis(exitState) : Dir.AXIS_X;
        double w = rect.axis1Size(), h = rect.axis2Size();
        int rot = srcAxis == exitAxis ? 0 : 90;
        double d2 = t.width() / 2.0 + (w - t.width()) * rel[0];
        double d3 = (h - t.height()) * rel[1];
        double d4 = 0.5 + rel[2];
        boolean xAxis = exitAxis == Dir.AXIS_X;
        double px = min.x() + (xAxis ? d2 : d4), py = min.y() + d3, pz = min.z() + (xAxis ? d4 : d2);
        double[] p = PortalShape.findCollisionFreePosition(target, t.collision(), px, py, pz, t.width(), t.height());
        // 찾았으면 PLAY_PORTAL_SOUND.then(placePortalTicket(found)), 만들었으면 .then(PLACE_PORTAL_TICKET) — 도착 칸
        Pos ticket = found != null ? found : new Pos(Entity.floor(p[0]), Entity.floor(p[1]), Entity.floor(p[2]));
        return new TeleportTransition(target, p[0], p[1], p[2], 0.0, 0.0, 0.0, rot, 0.0F, Relative.DELTA | Relative.ROTATION, true, ticket, false, found == null);
    }

    /** getCloneItemStack: 고를 아이템이 없다. */
    @Override
    public org.domi.furnace.server.entity.ItemStack cloneItem(int state, BlockLevel level, Pos pos, boolean includeData) {
        return org.domi.furnace.server.entity.ItemStack.EMPTY;
    }
}

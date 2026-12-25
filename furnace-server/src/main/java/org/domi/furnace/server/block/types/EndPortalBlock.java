// 바닐라 EndPortalBlock: 엔드 차원문. 안에 들어온 엔티티를 엔드(또는 엔드에서 오버월드)로 보낸다.
// 엔드로 가면 (100, 50, 0) 아래에 흑요석 단상을 만들고 서쪽을 보게 하며(플레이어는 한 칸 아래), 오버월드로 가면 월드 스폰 위 첫 빈 칸으로 간다.
// 플레이어가 엔드에서 나갈 때: 크레딧을 본 적 없으면 크레딧(Region), 있으면 리스폰 위치(findRespawnPositionAndUseSpawnBlock)로 — 둘 다 Region 이 맡는다.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.AABB;
import org.domi.furnace.server.entity.DimensionTransition;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.Portal;
import org.domi.furnace.server.entity.PortalTravel;
import org.domi.furnace.server.entity.Traveler;
import org.domi.furnace.server.world.gen.feature.EndPlatformFeature;

@VanillaPort("net.minecraft.world.level.block.EndPortalBlock")
public class EndPortalBlock extends BaseEntityBlock implements Portal {

    public static final String OVERWORLD = "minecraft:overworld", THE_END = "minecraft:the_end";
    /** ServerLevel.END_SPAWN_POINT. */
    public static final Pos END_SPAWN_POINT = new Pos(100, 50, 0);
    /** Direction.WEST.toYRot(). */
    private static final float WEST_YROT = 90.0F;

    public EndPortalBlock(int block) { super(block); }

    @Override
    public org.domi.furnace.server.block.entity.BlockEntity newBlockEntity(Pos pos, int state) {
        return new org.domi.furnace.server.block.entity.EndPortalBlockEntity(pos, state);
    }

    /** 모양 box(0, 6, 0, 16, 12, 16) 과 몸통이 겹치면(Shapes.joinIsNotEmpty) 포털 안이다. */
    public static boolean insideShape(AABB box, Pos pos) {
        double x0 = pos.x(), y0 = pos.y() + 0.375, z0 = pos.z(), x1 = pos.x() + 1.0, y1 = pos.y() + 0.75, z1 = pos.z() + 1.0;
        return box.maxX() - x0 > 1.0E-7 && x1 - box.minX() > 1.0E-7 && box.maxY() - y0 > 1.0E-7 && y1 - box.minY() > 1.0E-7
                && box.maxZ() - z0 > 1.0E-7 && z1 - box.minZ() > 1.0E-7;
    }

    @Override
    public void entityInside(int state, BlockLevel level, Pos pos, Entity entity) {
        if (entity.canUsePortal(false) && insideShape(entity.boundingBox(), pos)
                && level.gameEvents().entityPortalEnter(entity, pos, org.domi.furnace.server.plugin.GameEvents.PORTAL_END)) entity.setAsInsidePortal(this, pos);
    }

    /** 이 레벨에서 포털이 보내는 차원(엔드면 오버월드, 그 밖은 엔드). */
    public static String targetDimension(ChunkLevel from) { return isEnd(from) ? OVERWORLD : THE_END; }

    /** 엔드(또는 엔드 종류의 추가 월드)인가. */
    public static boolean isEnd(ChunkLevel level) {
        return THE_END.equals(level.dimension()) || level.dimensionType().sameLevel(org.domi.furnace.server.world.DimensionType.END);
    }

    /**
     * getPortalDestination 의 원천 쪽: 목적 차원과 목적 쪽 계산. 엔드로 가면 단상(5×5, 반경 2)과 도착 칸, 오버월드로 가면 공유 스폰 칸
     * (목적 레벨의 스폰을 써야 하므로 중심은 complete 에서 다시 본다 — 미리 올릴 범위도 목적 월드의 스폰 칸).
     * 플레이어가 오버월드로 나가는 경우는 Region 이 리스폰 위치로 처리한다(여기 오지 않는다).
     */
    @Override
    public PortalTravel prepareTravel(ChunkLevel level, Traveler t, Pos pos) {
        String key = targetDimension(level);
        boolean toEnd = THE_END.equals(key);
        if (toEnd) {
            // 플레이어는 1 아래, 서쪽. Paper 이벤트의 찾기·만들기 반경은 0
            var exit = new PortalTravel.Exit(key, END_SPAWN_POINT.x() + 0.5, END_SPAWN_POINT.y() - (t.isPlayer() ? 1.0 : 0.0), END_SPAWN_POINT.z() + 0.5,
                    WEST_YROT, t.xRot(), 0, true, 0);
            return new PortalTravel(key, END_SPAWN_POINT.x(), END_SPAWN_POINT.z(), 0, 2, target -> {
                // EndPlatformFeature.createEndPlatform(target, BlockPos.containing(spawn).below(), true)
                EndPlatformFeature.createEndPlatform(target, new Pos(END_SPAWN_POINT.x(), END_SPAWN_POINT.y() - 1, END_SPAWN_POINT.z()), true, t.entity());
                double[] v = DimensionTransition.rotateDelta(t.vx(), t.vz(), t.yRot(), exit.yaw());
                return DimensionTransition.portal(target, exit.x(), exit.y(), exit.z(), v[0], t.vy(), v[1], exit.yaw(), exit.pitch());
            }, exit, to -> redirected(t, to));
        }
        int[] spawn = level.sharedSpawnPosOf(key);
        return new PortalTravel(key, spawn[0], spawn[2], 0, 0, target -> {
            // Entity.adjustSpawnLocation: 공유 스폰 칸의 MOTION_BLOCKING_NO_LEAVES 높이 위, 바닥 가운데
            int[] sp = target.sharedSpawnPos();
            double x = sp[0] + 0.5, y = target.getMotionBlockingNoLeavesHeight(sp[0], sp[2]), z = sp[2] + 0.5;
            return DimensionTransition.portal(target, x, y, z, t.vx(), t.vy(), t.vz(), t.yRot(), t.xRot());
        });
    }

    /** 이벤트가 도착 자리를 바꾼 계획(Paper: 그 위치 그대로, 속도는 유지). 단상은 이 계획이 만들지 않는다(부르는 쪽이 원래 계획으로 먼저 만든다). */
    public static PortalTravel redirected(Traveler t, PortalTravel.Exit to) {
        return new PortalTravel(to.dimension(), Entity.floor(to.x()), Entity.floor(to.z()), 0, 0,
                target -> DimensionTransition.portal(target, to.x(), to.y(), to.z(), t.vx(), t.vy(), t.vz(), to.yaw(), to.pitch()), to, again -> redirected(t, again));
    }

    /** 플레이어가 엔드로 갈 때의 도착 위치: 단상을 만들고 END_SPAWN_POINT 한 칸 아래(바닐라는 플레이어만 1 내린다), 서쪽. */
    public static double[] playerEndArrival(ChunkLevel end) {
        EndPlatformFeature.createEndPlatform(end, new Pos(END_SPAWN_POINT.x(), END_SPAWN_POINT.y() - 1, END_SPAWN_POINT.z()), true, null);
        return new double[] {END_SPAWN_POINT.x() + 0.5, END_SPAWN_POINT.y() - 1.0, END_SPAWN_POINT.z() + 0.5, WEST_YROT};
    }
}

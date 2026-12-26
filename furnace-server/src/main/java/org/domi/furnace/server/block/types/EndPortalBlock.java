// 바닐라 EndPortalBlock: 엔드 차원문. 안에 들어온 엔티티를 엔드(또는 엔드에서 오버월드)로 보낸다.
// 엔드로 가면 (100, 50, 0) 아래에 흑요석 단상을 만들고(오버월드에서 온 플레이어는 한 칸 아래, 서쪽을 보고 멈춘다), 오버월드로 가면 월드 스폰 위 첫 빈 칸으로 간다.
// 플레이어가 엔드에서 나갈 때는 레벨에서 빼고 win_game 을 보낸다(Region). 지옥문과 달리 재사용 대기를 보지도 걸지도 않는다.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.AABB;
import org.domi.furnace.server.entity.DimensionTransition;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.Portal;
import org.domi.furnace.server.entity.PortalTravel;
import org.domi.furnace.server.entity.Traveler;
import org.domi.furnace.server.plugin.GameEvents;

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
        if (entity.canUsePortal(false) && insideShape(entity.boundingBox(), pos)) entity.enterEndPortal(this, pos);
    }

    /** 이 레벨에서 포털이 보내는 차원(엔드면 오버월드, 그 밖은 엔드). */
    public static String targetDimension(ChunkLevel from) { return isEnd(from) ? OVERWORLD : THE_END; }

    /** 엔드(또는 엔드 종류의 추가 월드)인가. */
    public static boolean isEnd(ChunkLevel level) {
        return THE_END.equals(level.dimension()) || level.dimensionType().sameLevel(org.domi.furnace.server.world.DimensionType.END);
    }

    /**
     * findDimensionEntryPoint 의 원천 쪽: 목적 차원과 목적 쪽 계산. 엔드로 가면 단상(5×5, 반경 2)과 도착 칸, 오버월드로 가면 공유 스폰 칸
     * (목적 레벨의 스폰을 써야 하므로 중심은 complete 에서 다시 본다 — 미리 올릴 범위도 목적 월드의 스폰 칸).
     * 플레이어가 오버월드로 나가는 경우는 Region 이 처리한다(여기 오지 않는다).
     */
    @Override
    public PortalTravel prepareTravel(ChunkLevel level, Traveler t, Pos pos) {
        String key = targetDimension(level);
        if (THE_END.equals(key)) {
            boolean player = t.isPlayer();   // Paper 이벤트에 싣는 회전: 플레이어는 자기 것, 엔티티는 0
            return to(level, t, new PortalTravel.Exit(key, END_SPAWN_POINT.x() + 0.5, END_SPAWN_POINT.y(), END_SPAWN_POINT.z() + 0.5,
                    player ? t.yRot() : 0.0F, player ? t.xRot() : 0.0F, 0, player, 0));
        }
        int[] spawn = level.sharedSpawnPosOf(key);
        return new PortalTravel(key, spawn[0], spawn[2], 0, 0, target -> {
            // getHeightmapPos: 공유 스폰 칸의 MOTION_BLOCKING_NO_LEAVES 높이 위, 바닥 가운데
            int[] sp = target.sharedSpawnPos();
            return arrival(target, sp[0] + 0.5, target.getMotionBlockingNoLeavesHeight(sp[0], sp[2]), sp[2] + 0.5, t);
        });
    }

    /**
     * 도착 자리 at 으로 가는 계획(이벤트가 자리를 바꾸면 그 값으로 다시 부른다). 회전과 속도는 떠날 때 것 그대로. 엔드에 닿으면 단상을 놓는다:
     * 엔티티는 늘 정해진 자리(makeObsidianPlatform), 플레이어는 도착 자리 둘레(createEndPlatform — 이벤트가 만들지 말라고 하면 안 놓는다).
     */
    public static PortalTravel to(ChunkLevel level, Traveler t, PortalTravel.Exit at) {
        boolean fromOverworld = level.dimensionType().sameLevel(org.domi.furnace.server.world.DimensionType.OVERWORLD);
        return new PortalTravel(at.dimension(), Entity.floor(at.x()), Entity.floor(at.z()), 0, 2, target -> {
            boolean end = isEnd(target);
            if (!t.isPlayer()) {
                if (end) makeObsidianPlatform(target, t.entity());
                return arrival(target, at.x(), at.y(), at.z(), t);
            }
            double y = fromOverworld && end ? at.y() - 1.0 : at.y();
            if (end && at.canCreate()) createEndPlatform(target, new Pos(Entity.floor(at.x()), Entity.floor(y), Entity.floor(at.z())), t.entity());
            return fromOverworld && end ? new DimensionTransition(target, at.x(), y, at.z(), 0.0, 0.0, 0.0, WEST_YROT, 0.0F, true, null, false)
                    : arrival(target, at.x(), y, at.z(), t);
        }, at, again -> to(level, t, again));
    }

    private static DimensionTransition arrival(ChunkLevel target, double x, double y, double z, Traveler t) {
        return new DimensionTransition(target, x, y, z, t.vx(), t.vy(), t.vz(), t.yRot(), t.xRot(), true, null, false);
    }

    /** ServerPlayer.createEndPlatform: 도착 칸 둘레 5×5 — z → x → y(-1..2) 순으로 아래 줄은 흑요석, 위 세 칸은 공기. */
    public static void createEndPlatform(BlockLevel level, Pos center, Object entity) {
        var changes = new java.util.ArrayList<GameEvents.PortalBlock>(100);
        int obsidian = B.defaultState("minecraft:obsidian"), air = B.defaultState("minecraft:air");
        for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) for (int dy = -1; dy < 3; dy++) {
            changes.add(new GameEvents.PortalBlock(center.offset(dx, dy, dz), dy == -1 ? obsidian : air));
        }
        place(level, changes, entity);
    }

    /** ServerLevel.makeObsidianPlatform: END_SPAWN_POINT 아래에 공기 세 층을 먼저, 그다음 흑요석 한 층(betweenClosed — x 가 가장 안쪽). */
    public static void makeObsidianPlatform(BlockLevel level, Object entity) {
        var changes = new java.util.ArrayList<GameEvents.PortalBlock>(100);
        int obsidian = B.defaultState("minecraft:obsidian"), air = B.defaultState("minecraft:air");
        Pos floor = END_SPAWN_POINT.offset(0, -2, 0);
        for (int dz = -2; dz <= 2; dz++) for (int dy = 1; dy <= 3; dy++) for (int dx = -2; dx <= 2; dx++) {
            changes.add(new GameEvents.PortalBlock(floor.offset(dx, dy, dz), air));
        }
        for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) changes.add(new GameEvents.PortalBlock(floor.offset(dx, 0, dz), obsidian));
        place(level, changes, entity);
    }

    /** Paper 는 PortalCreateEvent(END_PLATFORM)를 부른 뒤(취소면 아무것도 안 한다) 모아 둔 칸을 플래그 3 으로 놓는다. 있던 블록은 떨구지 않는다. */
    private static void place(BlockLevel level, java.util.List<GameEvents.PortalBlock> changes, Object entity) {
        if (!level.gameEvents().portalCreate(level.dimension(), changes, GameEvents.PORTAL_END_PLATFORM, entity)) return;
        for (var c : changes) level.setBlock(c.pos(), c.state(), 3);
    }
}

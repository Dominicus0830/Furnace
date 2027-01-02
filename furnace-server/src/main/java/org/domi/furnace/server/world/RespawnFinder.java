// 리스폰 위치 찾기(바닐라 ServerPlayer.findRespawnPositionAndUseSpawnBlock · findRespawnAndUseSpawnBlock). 리스폰 차원의 블록을 읽고
// (정박기 충전을 쓰고) 하므로 그 차원 region 스레드에서 계산한다. 리스폰 블록이 없으면 오버월드 월드 스폰(no_respawn_block_available).
package org.domi.furnace.server.world;

import java.util.function.Consumer;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.types.BedBlock;
import org.domi.furnace.server.block.types.RespawnAnchorBlock;
import org.domi.furnace.server.entity.TeleportTransition;
import org.domi.furnace.server.entity.DismountHelper;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PortalTravel;
import org.domi.furnace.server.entity.Vec3;
import org.domi.furnace.server.entity.ai.control.Mth;

@org.domi.furnace.server.VanillaPort("net.minecraft.server.level.ServerPlayer")
public final class RespawnFinder {

    private RespawnFinder() {}

    /** ServerPlayer.RespawnPosAngle: 설 자리와 바라볼 방향. */
    public record Spot(double x, double y, double z, float yaw, float pitch, int kind) {
        public Spot(double x, double y, double z, float yaw, int kind) { this(x, y, z, yaw, 0.0F, kind); }

        /** 강제 지점(침대도 정박기도 아님). */
        public Spot(double x, double y, double z, float yaw) { this(x, y, z, yaw, KIND_FORCED); }
    }

    /** RespawnPosAngle 의 (isBedSpawn, isAnchorSpawn) 짝: 강제 지점 (false,false), 침대 (true,false), 정박기 (false,true). */
    public static final int KIND_FORCED = 0, KIND_BED = 1, KIND_ANCHOR = 2;

    /**
     * 첫 단계의 결과. transition 이 있으면 그 차원 그 자리(level 은 그 차원 region 레벨). 없으면 오버월드 월드 스폰으로 가고,
     * missing 이면 리스폰 블록이 없다는 알림(리스폰 지점은 이어받지 않는다). depleteSoundSeed 는 리스폰 지점 칸이 정박기면 그 소리 씨앗.
     */
    public record Outcome(World world, TeleportTransition transition, boolean missing, Long depleteSoundSeed, int kind) {
        public Outcome(World world, TeleportTransition transition, boolean missing, Long depleteSoundSeed) {
            this(world, transition, missing, depleteSoundSeed, KIND_FORCED);
        }
    }

    /** 이 월드 무리의 그 차원 월드(서버 getLevel). 없으면 null. */
    static World worldFor(World any, String dimension) {
        if (any.dimension().equals(dimension)) return any;
        return any.otherWorld(dimension);
    }

    /** 오버월드 월드(다차원이 아니면 이 월드). */
    public static World overworld(World any) {
        World w = worldFor(any, DimensionType.OVERWORLD.levelKey());
        return w != null ? w : any;
    }

    /** 월드 스폰(바닐라 overworldData().getRespawnData() — 주 월드 것, 차원은 그 안에 있다). */
    public static SpawnPoint globalSpawn(World any) { return overworld(any).defaultSpawn(); }

    /** MinecraftServer.findRespawnDimension: 월드 스폰의 차원(없으면 오버월드). */
    public static World respawnWorld(World any) {
        World over = overworld(any);
        String dimension = over.defaultSpawn().dimension();
        World w = dimension == null ? null : worldFor(over, dimension);
        return w != null ? w : over;
    }

    /**
     * findRespawnPositionAndUseSpawnBlock(keepAllPlayerData) 의 첫 단계: 리스폰 지점과 그 차원이 있으면 그 차원 region 에서 블록을 보고
     * done(결과) — 리스폰 지점이 없거나 차원이 없으면 바로 done(월드 스폰, 알림 없음). done 은 아무 스레드에서나 불린다.
     */
    public static void find(World src, Player p, boolean keepAllPlayerData, Consumer<Outcome> done) { find(src, p, keepAllPlayerData, false, done); }

    /** here: 부른 스레드에서 바로 계산하고 done 까지 부른 뒤 돌아온다({@link #readyHere} 가 참이었을 때만). */
    public static void find(World src, Player p, boolean keepAllPlayerData, boolean here, Consumer<Outcome> done) {
        var v = p.vitals();
        int[] rp = v.respawnPos();
        float angle = v.respawnAngle(), pitch = v.respawnPitch();
        boolean forced = v.respawnForced();
        World target = rp == null ? null : worldFor(src, v.respawnDimension());
        if (rp == null || target == null) {
            done.accept(new Outcome(null, null, false, null));
            return;
        }
        Pos pos = new Pos(rp[0], rp[1], rp[2]);
        Long[] seed = new Long[1];
        int[] kind = new int[1];
        target.completeTravel(new PortalTravel(target.dimension(), rp[0], rp[2], 0, 2, level -> {
            Spot s = findRespawnAndUseSpawnBlock(level, pos, angle, pitch, forced, keepAllPlayerData);
            if (s == null) return null;
            kind[0] = s.kind();
            // PlayerList.respawn: keepAllPlayerData 가 아니면 리스폰 지점 칸이 정박기일 때 deplete 소리(씨앗 = 레벨 난수)
            if (!keepAllPlayerData && B.is(level.getBlockState(pos), "minecraft:respawn_anchor")) {
                seed[0] = level.random().nextLong();
            }
            return new TeleportTransition(level, s.x(), s.y(), s.z(), 0, 0, 0, s.yaw(), s.pitch());
        }), here, (level, t) -> done.accept(t == null ? new Outcome(null, null, true, null) : new Outcome(target, t, false, seed[0], kind[0])));
    }

    /** 월드 스폰 흩뿌리기에서 미리 올릴 최대 반경(블록). 이보다 큰 spawnRadius 는 올라와 있는 청크 안에서만 고른다(바닐라는 필요할 때 불러온다). */
    public static final int MAX_SPAWN_PRELOAD = 32;

    /**
     * 월드 스폰의 설 자리(PlayerSpawnFinder.findSpawn(차원, 월드 스폰).getBottomCenter()), 회전은 월드 스폰의 yaw·pitch.
     * 그 차원 region 스레드에서 계산하고 done(자리)는 아무 스레드에서나. 못 정하면 월드 스폰 그대로.
     * borderAdjusted: 되살아날 때는 보더 밖 스폰을 보더 가운데 꼭대기로 바꾼 값(Level.getWorldBorderAdjustedRespawnData)에서,
     * 처음 들어올 때(PrepareSpawnTask)는 적힌 값에서 찾는다.
     */
    public static void worldSpawn(World any, boolean borderAdjusted, boolean here, Consumer<Spot> done) {
        World target = respawnWorld(any);
        SpawnPoint spawn = globalSpawn(any);
        Pos center = borderAdjusted ? outsideBorderCenter(target, spawn) : null;
        int x = center != null ? center.x() : spawn.x(), z = center != null ? center.z() : spawn.z();
        int radius = target.levelServices().gameRuleInt("spawnRadius");
        boolean adventure = target.levelServices().worldAdventure();
        Spot fallback = new Spot(spawn.playerX(), spawn.playerY(), spawn.playerZ(), spawn.yaw(), spawn.pitch(), KIND_FORCED);
        Spot[] out = new Spot[1];
        int pre = Math.min(Math.max(0, radius), MAX_SPAWN_PRELOAD);
        target.completeTravel(new PortalTravel(target.dimension(), x, z, 0, pre, level -> {
            Pos from = new Pos(x, center != null ? level.getMotionBlockingHeight(x, z) : spawn.y(), z);
            Pos p = org.domi.furnace.server.block.SpawnLocation.adjust(level, from, radius, adventure);
            Spot s = new Spot(p.x() + 0.5, p.y(), p.z() + 0.5, spawn.yaw(), spawn.pitch(), KIND_FORCED);
            out[0] = s;
            return new TeleportTransition(level, s.x(), s.y(), s.z(), 0, 0, 0, spawn.yaw(), spawn.pitch());
        }), here, (level, t) -> done.accept(out[0] != null ? out[0] : fallback));
    }

    /** 스폰이 보더 밖이면 보더 가운데 칸(높이는 그 청크를 올린 뒤), 안이면 null. */
    private static Pos outsideBorderCenter(World target, SpawnPoint spawn) {
        var border = target.border();
        if (border.isWithinBounds(spawn.x(), spawn.z())) return null;
        return new Pos(Mth.floor(border.getCenterX()), 0, Mth.floor(border.getCenterZ()));
    }

    /**
     * 전역 스레드의 빌림 구간에서: 이 플레이어의 리스폰 지점 둘레와 오버월드 월드 스폰 둘레를 이 스레드가 바로 볼 수 있게 올리고 빌린다. 거짓이면
     * (빌릴 수 없거나 청크가 아직 한 region 에 모이지 않았다) 아무 부작용도 없다 — 비동기 길로 한다.
     */
    public static boolean readyHere(World src, Player p) {
        World over = respawnWorld(src);
        SpawnPoint spawn = globalSpawn(src);
        Pos center = outsideBorderCenter(over, spawn);
        int pre = Math.min(Math.max(0, over.levelServices().gameRuleInt("spawnRadius")), MAX_SPAWN_PRELOAD);
        if (!over.travelReadyHere(center != null ? center.x() : spawn.x(), center != null ? center.z() : spawn.z(), pre)) return false;
        int[] rp = p.vitals().respawnPos();
        World target = rp == null ? null : worldFor(src, p.vitals().respawnDimension());
        return target == null || target.travelReadyHere(rp[0], rp[2], 2);
    }

    /** {@link #travel} 의 도착: 목적 레벨과 목적지(못 정하면 둘 다 null), 월드 스폰인가, 자리 종류({@code KIND_*}). */
    @FunctionalInterface
    public interface Arrival { void at(ChunkLevel level, TeleportTransition t, boolean worldSpawn, int kind); }

    /** find 뒤 월드 스폰까지 이어 목적지를 정한다(엔드 귀환 — 정박기 충전은 쓰지 않는다): arrive 를 목적 region 스레드에서. */
    public static void travel(World src, Player p, Arrival arrive) {
        find(src, p, true, o -> {   // findRespawnPositionAndUseSpawnBlock(false): 충전을 쓰는 것은 죽어서 되살아날 때뿐이다
            if (o.transition() != null) {
                arrive.at(o.transition().newLevel(), o.transition(), false, o.kind());
                return;
            }
            World over = respawnWorld(src);
            SpawnPoint spawn = globalSpawn(src);
            Pos center = outsideBorderCenter(over, spawn);
            int x = center != null ? center.x() : spawn.x(), z = center != null ? center.z() : spawn.z();
            int radius = over.levelServices().gameRuleInt("spawnRadius");
            boolean adventure = over.levelServices().worldAdventure();
            over.completeTravel(new PortalTravel(over.dimension(), x, z, 0, Math.min(Math.max(0, radius), MAX_SPAWN_PRELOAD), level -> {
                Pos from = new Pos(x, center != null ? level.getMotionBlockingHeight(x, z) : spawn.y(), z);
                Pos at = org.domi.furnace.server.block.SpawnLocation.adjust(level, from, radius, adventure);
                return new TeleportTransition(level, at.x() + 0.5, at.y(), at.z() + 0.5, 0, 0, 0, spawn.yaw(), spawn.pitch(), false, null, o.missing());
            }), (level, t) -> arrive.at(level, t, true, KIND_FORCED));
        });
    }

    /**
     * ServerPlayer.findRespawnAndUseSpawnBlock(level, pos, angle, forced, keepAllPlayerData): 충전된(또는 강제) 정박기면 그 둘레에서 설 자리
     * (강제도 keepAll 도 아니면 충전 1 소모), 침대면 침대에서 일어설 자리, 아니면 강제 스폰 지점에서만 그 칸·위 칸이 리스폰 가능하면 그 칸.
     * 정박기·침대는 그 블록 쪽을 바라본다. 없으면 null.
     */
    public static Spot findRespawnAndUseSpawnBlock(ChunkLevel level, Pos pos, float angle, boolean forced, boolean keepAllPlayerData) {
        return findRespawnAndUseSpawnBlock(level, pos, angle, 0.0F, forced, keepAllPlayerData);
    }

    public static Spot findRespawnAndUseSpawnBlock(ChunkLevel level, Pos pos, float angle, float pitch, boolean forced, boolean keepAllPlayerData) {
        int st = level.getBlockState(pos);
        var behavior = B.behavior(st);
        if (behavior instanceof RespawnAnchorBlock && (forced || RespawnAnchorBlock.charge(st) > 0) && RespawnAnchorBlock.canSetSpawn(level)) {
            Vec3 v = RespawnAnchorBlock.findStandUpPosition(level, pos);
            if (!forced && !keepAllPlayerData && v != null) level.setBlock(pos, RespawnAnchorBlock.withCharge(st, RespawnAnchorBlock.charge(st) - 1), 3);
            return v == null ? null : new Spot(v.x(), v.y(), v.z(), lookAtYaw(v, pos), KIND_ANCHOR);
        } else if (behavior instanceof BedBlock && BedBlock.canSetSpawn(level)) {
            int facing = Dir.byName(B.prop("facing").valueName(st));
            Vec3 v = DismountHelper.playerBedStandUpPosition(level, pos, facing, angle);
            return v == null ? null : new Spot(v.x(), v.y(), v.z(), lookAtYaw(v, pos), KIND_BED);
        } else if (!forced) {
            return null;
        }
        int above = level.getBlockState(pos.above());
        return isPossibleToRespawnInThis(st) && isPossibleToRespawnInThis(above) 
                ? new Spot(pos.x() + 0.5, pos.y() + 0.1, pos.z() + 0.5, angle, pitch, KIND_FORCED) : null;
    }

    /** Block.isPossibleToRespawnInThis: 단단하지 않고 액체가 아님. */
    static boolean isPossibleToRespawnInThis(int state) {
        var attrs = BlockAttrs.get();
        return !attrs.isSolid(state) && !attrs.isLiquid(state);
    }

    /** RespawnPosAngle.calculateLookAtYaw: atBottomCenterOf(towards) − pos 를 정규화해 wrapDegrees(atan2(z, x) × 57.2957763671875 − 90). */
    public static float lookAtYaw(Vec3 from, Pos towards) {
        double dx = towards.x() + 0.5 - from.x(), dy = towards.y() - from.y(), dz = towards.z() + 0.5 - from.z();
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1.0E-5F) {
            dx = 0.0;
            dz = 0.0;
        } else {
            dx /= len;
            dz /= len;
        }
        double d = Mth.atan2(dz, dx) * 57.2957763671875 - 90.0;
        double e = d % 360.0;
        if (e >= 180.0) e -= 360.0;
        if (e < -180.0) e += 360.0;
        return (float) e;
    }
}

package org.domi.furnace.compat.nms;

import ca.spottedleaf.moonrise.common.list.ReferenceList;
import ca.spottedleaf.moonrise.common.misc.NearbyPlayers;
import ca.spottedleaf.moonrise.patches.chunk_system.level.chunk.ChunkData;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.compat.nms.link.LinkTarget;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerChunkCache.ChunkAndHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.LevelChunk;
import org.bukkit.entity.SpawnCategory;

/**
 * 월드 전체를 훑는 Paper 값: 단계별 청크 목록, 청크마다의 가까운 플레이어, 자연 스폰 셈(2026-12-23, 설계 docs/compat/spawning-and-chunk-lists-2026-12-23.md).
 * Paper 는 주 스레드가 틱마다 고치는 표를 들고 있고, 서버는 region 마다 나눠 들어 이런 표가 없다 — 물을 때 만든다.
 */
public final class NmsSpawning {
    private NmsSpawning() {}

    /** 만든 틱과 그때의 표. */
    public record Near(int tick, NearbyPlayers players) {}

    /** 센 틱과 그 셈. */
    public record Counted(int tick, NaturalSpawner.SpawnState state) {}

    /** 로드된 청크 가운데 그 단계 이상인 것(새 목록). */
    public static ReferenceList<ChunkAndHolder> chunksFrom(ServerLevel level, FullChunkStatus least) {
        var world = level.getWorld().furnaceHandle();
        NmsLevels.bridge().claimWorld(world);
        int[] found = await(NmsLevels.bridge().chunkStages(world));
        var out = new ReferenceList<ChunkAndHolder>();
        for (int i = 0; i < found.length; i += 3) {
            if (found[i + 2] < least.ordinal()) continue;
            LevelChunk chunk = level.getChunkSource().getChunkNow(found[i], found[i + 1]);
            if (chunk != null) out.add(chunk.moonrise$getChunkAndHolder());
        }
        return out;
    }

    /** Paper PlatformHooks 의 플레이어 거리(Paper 는 청크 로더의 값, 여기서는 서버가 그 플레이어에게 쓰는 값). */
    @LinkTarget(check = "read=any")
    public static int viewDistance(Object self, net.minecraft.server.level.ServerPlayer p) { return p.getBukkitEntity().getViewDistance(); }

    @LinkTarget(check = "read=any")
    public static int tickViewDistance(Object self, net.minecraft.server.level.ServerPlayer p) { return p.getBukkitEntity().getSimulationDistance(); }

    @LinkTarget(check = "read=any")
    public static int sendViewDistance(Object self, net.minecraft.server.level.ServerPlayer p) { return p.getBukkitEntity().getSendViewDistance(); }

    /** 지금 플레이어 자리로 만든 표. */
    public static Near near(ServerLevel level, int tick) {
        BUILDING.set(true);
        try {
            var table = new NearbyPlayers(level);
            for (ServerPlayer p : level.players()) table.addPlayer(p);
            return new Near(tick, table);
        } finally {
            BUILDING.remove();
        }
    }

    private static final ThreadLocal<Boolean> BUILDING = new ThreadLocal<>();

    /** 이 스레드가 지금 가까운 플레이어 표를 만드는 중인지. */
    public static boolean building() { return BUILDING.get() != null; }

    /** 청크 덤 자료에 이 틱의 가까운 플레이어를 채운 것. 붙잡아 둔 것도 없고 로드되지도 않았으면 null. */
    public static ChunkData chunkData(Level level, long key, ChunkData held) {
        int x = ChunkPos.getX(key), z = ChunkPos.getZ(key);
        if (held == null) {
            if (level.moonrise$getFullChunkIfLoaded(x, z) == null) return null;
            held = new ChunkData();
            held.increaseRef();
        }
        held.nearbyPlayers = level instanceof ServerLevel server ? server.moonrise$getNearbyPlayers().getChunk(x, z) : null;
        return held;
    }

    /** Paper ServerChunkCache.tickChunks 의 셈: 플레이어마다의 몹 수를 비우고, 쉬는 수를 하나 줄인 뒤 월드의 몹을 모두 센다. */
    public static Counted count(ServerLevel level, int tick) {
        for (ServerPlayer p : level.players()) {
            Arrays.fill(p.mobCounts, 0);
            for (int i = 0; i < p.mobBackoffCounts.length; i++) if (p.mobBackoffCounts[i] > 0) p.mobBackoffCounts[i]--;
        }
        var chunks = level.getChunkSource();
        NaturalSpawner.ChunkGetter full = (pos, use) -> {
            LevelChunk chunk = chunks.getChunkNow(ChunkPos.getX(pos), ChunkPos.getZ(pos));
            if (chunk != null) use.accept(chunk);
        };
        return new Counted(tick, NaturalSpawner.createState(chunks.chunkMap.getDistanceManager().getNaturalSpawnChunkCount(), level.moonrise$getEntityLookup().getAll(), full, null, true));
    }

    /** Paper {@code Level.ticksPerSpawnCategory}: 종류마다 스폰을 해 보는 간격. 읽을 때의 월드 값이고, 넣으면 월드 값도 바뀐다. */
    public static Object2LongOpenHashMap<SpawnCategory> ticksPerSpawnCategory(Level level) {
        var out = new Intervals(level);
        for (SpawnCategory c : SpawnCategory.values()) {
            if (org.bukkit.craftbukkit.util.CraftSpawnCategory.isValidForLimits(c)) out.read(c, level.getWorld().getTicksPerSpawns(c));
        }
        return out;
    }

    private static final class Intervals extends Object2LongOpenHashMap<SpawnCategory> {
        private final transient Level level;

        Intervals(Level level) { this.level = level; }

        void read(SpawnCategory category, long ticks) { super.put(category, ticks); }

        @Override
        public long put(SpawnCategory category, long ticks) {
            level.getWorld().setTicksPerSpawns(category, (int) ticks);
            return super.put(category, ticks);
        }
    }

    private static <T> T await(CompletableFuture<T> f) {
        try {
            return f.isDone() ? f.join() : f.get(10, TimeUnit.SECONDS);   // 안 끝난 채 기다리는 것은 region 을 가질 수 없는 비동기 스레드뿐이다
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException e) {
            throw new IllegalStateException("world lookup did not finish", e);
        }
    }
}

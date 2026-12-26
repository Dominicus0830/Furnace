package org.domi.furnace.compat.nms;

import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import io.papermc.paper.util.maplist.IteratorSafeOrderedReferenceSet;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.LevelChunk;
import org.bukkit.entity.SpawnCategory;

/**
 * 월드 전체를 훑는 Paper 값: 단계별 청크 묶음, 자연 스폰 셈(2026-12-23, 설계 docs/compat/spawning-and-chunk-lists-2026-12-23.md).
 * Paper 는 주 스레드가 틱마다 고치는 표를 들고 있고, 서버는 region 마다 나눠 들어 이런 표가 없다 — 물을 때 만든다.
 */
public final class NmsSpawning {
    private NmsSpawning() {}

    /** 센 틱과 그 셈. */
    public record Counted(int tick, NaturalSpawner.SpawnState state) {}

    /** Paper {@code ServerChunkCache.tickingChunks}: 블록 틱 단계까지 오른 청크. Paper 는 살아 있는 묶음이지만 여기서는 읽을 때마다 새 묶음이다(넣고 빼도 서버는 안 바뀐다). */
    public static IteratorSafeOrderedReferenceSet<LevelChunk> tickingChunks(ServerChunkCache self) { return chunksFrom(self.chunkMap.level, FullChunkStatus.BLOCK_TICKING); }

    /** Paper {@code ServerChunkCache.entityTickingChunks}: 엔티티 틱 단계까지 오른 청크({@link #tickingChunks} 와 같은 규칙). */
    public static IteratorSafeOrderedReferenceSet<LevelChunk> entityTickingChunks(ServerChunkCache self) { return chunksFrom(self.chunkMap.level, FullChunkStatus.ENTITY_TICKING); }

    /** 로드된 청크 가운데 그 단계 이상인 것. 단계는 region 마다 그 region 에서 읽는다. */
    private static IteratorSafeOrderedReferenceSet<LevelChunk> chunksFrom(ServerLevel level, FullChunkStatus least) {
        var world = level.getWorld().furnaceHandle();
        NmsLevels.bridge().claimWorld(world);
        int[] found = await(NmsLevels.bridge().chunkStages(world));
        var out = new IteratorSafeOrderedReferenceSet<LevelChunk>();
        for (int i = 0; i < found.length; i += 3) {
            if (found[i + 2] < least.ordinal()) continue;
            LevelChunk chunk = level.getChunkSource().getChunkNow(found[i], found[i + 1]);
            if (chunk != null) out.add(chunk);
        }
        return out;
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
        return new Counted(tick, NaturalSpawner.createState(chunks.chunkMap.getDistanceManager().getNaturalSpawnChunkCount(), level.getEntityLookup().getAll(), full, null, true));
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

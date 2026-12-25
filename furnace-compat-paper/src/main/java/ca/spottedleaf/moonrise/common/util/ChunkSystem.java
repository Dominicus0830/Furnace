package ca.spottedleaf.moonrise.common.util;

import ca.spottedleaf.concurrentutil.executor.standard.PrioritisedExecutor;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.domi.furnace.compat.nms.NmsChunkLoads;

/**
 * Paper(Moonrise) 청크 시스템의 바깥 면 — 플러그인이 청크를 비동기로 불러오고(지도 그리기 등) 로드된 청크를 훑는 길. 몸통은 {@link NmsChunkLoads} 다.
 * 우선순위는 값만 검사한다(Furnace 는 플레이어 시야의 청크를 먼저 만들고 플러그인 요청은 들어온 순서로 한다). 청크 단계가 바뀔 때 청크 시스템이 스스로 부르는 훅
 * ({@code onChunkBorder} 등)과 플레이어 거리 지도는 Furnace 에 그 상태가 없어 여기 두지 않는다.
 */
public final class ChunkSystem {

    private ChunkSystem() {}

    private static void check(final PrioritisedExecutor.Priority priority) {
        if (!PrioritisedExecutor.Priority.isValidPriority(priority)) throw new IllegalArgumentException("Invalid priority " + priority);
    }

    public static void scheduleChunkTask(final ServerLevel level, final int chunkX, final int chunkZ, final Runnable run) {
        scheduleChunkTask(level, chunkX, chunkZ, run, PrioritisedExecutor.Priority.NORMAL);
    }

    /** 그 청크의 주인 region 스레드에서 돌린다(Paper: 주 스레드의 청크 작업 줄). */
    public static void scheduleChunkTask(final ServerLevel level, final int chunkX, final int chunkZ, final Runnable run, final PrioritisedExecutor.Priority priority) {
        check(priority);
        NmsChunkLoads.runAtChunk(level, chunkX, chunkZ, run);
    }

    /** gen 이 거짓이면 저장된 청크가 toStatus 에 이를 때만 불러오고, 아니면 onComplete 에 null 을 준다. */
    public static void scheduleChunkLoad(final ServerLevel level, final int chunkX, final int chunkZ, final boolean gen, final ChunkStatus toStatus, final boolean addTicket,
                                         final PrioritisedExecutor.Priority priority, final Consumer<ChunkAccess> onComplete) {
        check(priority);
        NmsChunkLoads.schedule(level, chunkX, chunkZ, gen, toStatus, addTicket, onComplete);
    }

    public static void scheduleChunkLoad(final ServerLevel level, final int chunkX, final int chunkZ, final ChunkStatus toStatus, final boolean addTicket,
                                         final PrioritisedExecutor.Priority priority, final Consumer<ChunkAccess> onComplete) {
        scheduleChunkLoad(level, chunkX, chunkZ, true, toStatus, addTicket, priority, onComplete);
    }

    public static void scheduleTickingState(final ServerLevel level, final int chunkX, final int chunkZ, final FullChunkStatus toStatus, final boolean addTicket,
                                            final PrioritisedExecutor.Priority priority, final Consumer<LevelChunk> onComplete) {
        check(priority);
        NmsChunkLoads.scheduleTicking(level, chunkX, chunkZ, toStatus, addTicket, onComplete);
    }

    /** 로드된 청크의 자리들(새 목록). Furnace 는 불러오는 중인 자리를 내주지 않는다. */
    public static List<ChunkHolder> getVisibleChunkHolders(final ServerLevel level) {
        final int[] c = level.getWorld().furnaceHandle().loadedChunkCoords();
        final List<ChunkHolder> out = new ArrayList<>(c.length / 2);
        for (int i = 0; i + 1 < c.length; i += 2) {
            final ChunkHolder h = level.getChunkSource().chunkMap.getVisibleChunkIfPresent(ChunkPos.asLong(c[i], c[i + 1]));
            if (h != null) out.add(h);
        }
        return out;
    }

    public static List<ChunkHolder> getUpdatingChunkHolders(final ServerLevel level) { return getVisibleChunkHolders(level); }

    public static int getVisibleChunkHolderCount(final ServerLevel level) { return level.getChunkSource().getLoadedChunksCount(); }

    public static int getUpdatingChunkHolderCount(final ServerLevel level) { return getVisibleChunkHolderCount(level); }

    public static boolean hasAnyChunkHolders(final ServerLevel level) { return getUpdatingChunkHolderCount(level) != 0; }

    /** Paper 와 같다: 늘 참. */
    public static boolean screenEntity(final ServerLevel level, final Entity entity) { return true; }

    /** Paper 와 같다: 늘 null. */
    public static ChunkHolder getUnloadingChunkHolder(final ServerLevel level, final int chunkX, final int chunkZ) { return null; }

    public static int getSendViewDistance(final ServerPlayer player) { return player.getBukkitEntity().getSendViewDistance(); }

    /** 1.21.3 에서 getLoadViewDistance 를 대신한다: Paper {@code Player#getViewDistance} 와 같은 값. */
    public static int getViewDistance(final ServerPlayer player) { return player.getBukkitEntity().getViewDistance(); }

    public static int getTickViewDistance(final ServerPlayer player) { return player.getBukkitEntity().getSimulationDistance(); }
}

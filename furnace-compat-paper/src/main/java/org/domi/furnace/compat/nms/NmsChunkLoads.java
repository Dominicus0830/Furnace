package org.domi.furnace.compat.nms;

import io.papermc.paper.chunk.system.scheduling.ChunkTaskScheduler;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.FurnaceUngeneratedChunk;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.ChunkStatus;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.World;
import org.domi.furnace.compat.i18n.CompatLang;
import org.domi.furnace.compat.thread.PrimaryThread;
import org.slf4j.LoggerFactory;

/**
 * 청크를 단계({@link ChunkStatus})까지 비동기로 불러오기 — moonrise {@code ChunkSystem.scheduleChunkLoad}·바닐라 {@code getChunkFuture} 의 공통 몸통.
 *
 * <p>바닐라의 EMPTY 단계는 "디스크에 있는 것만 읽는다"이다: 만들지 않고, 월드에 올리지 않고, 불러오기 이벤트도 없다. Furnace 도 그렇게 한다 — 저장된 다 만든 청크는
 * 바닐라처럼 {@link ImposterProtoChunk} 로 감싸 주고, 저장된 적 없는 자리는 단계가 EMPTY 인 빈 청크를 준다. 이미 올라와 있으면 그 {@link LevelChunk} 다.
 *
 * <p>끝나는 스레드: 올라온 청크를 주는 결과는 그 청크의 주인 region 스레드(살아 있는 값을 읽고 쓴다), 올리지 않은 결과는 전역 스레드(Paper 의 주 스레드 자리).
 *
 * <p>Paper 와 다른 점: EMPTY 와 FULL 사이의 단계를 만들면서 달라고 하면 서버는 중간 단계를 내주지 않으므로 다 만들어서 준다(단계는 "그 단계 이상"이라 맞다).
 * 저장된 청크가 다 만든 것이 아니면(바닐라가 남긴 생성 중 청크) EMPTY 로 본다.
 */
public final class NmsChunkLoads {

    private NmsChunkLoads() {}

    private static final net.minecraft.server.level.TicketType<Long> LOAD_TICKET = net.minecraft.server.level.TicketType.create("chunk_load", Long::compareTo);
    private static final java.util.concurrent.atomic.AtomicLong TICKET_IDS = new java.util.concurrent.atomic.AtomicLong();

    /** 이 단계 이상이 된 그 청크. gen 이 거짓이고 저장된 것이 그 단계에 못 미치면 null 로 끝난다. 아무 스레드. */
    public static CompletableFuture<ChunkAccess> load(ServerLevel level, int x, int z, ChunkStatus status, boolean gen) {
        java.util.Objects.requireNonNull(status, "status");
        if (status == ChunkStatus.FULL) return full(level, x, z, gen).thenApply(c -> c);
        CompletableFuture<ChunkAccess> stored = stored(level, x, z);
        if (status == ChunkStatus.EMPTY) return stored;
        return stored.thenCompose(c -> {
            if (c.getStatus().isOrAfter(status)) return CompletableFuture.completedFuture(c);
            return gen ? full(level, x, z, true).<ChunkAccess>thenApply(f -> f) : CompletableFuture.completedFuture(null);
        });
    }

    /** 다 만든 청크를 월드에 올려 준다(없고 gen 이 거짓이면 null). 주인 region 스레드에서 끝난다. */
    private static CompletableFuture<LevelChunk> full(ServerLevel level, int x, int z, boolean gen) {
        CompletableFuture<LevelChunk> out = new CompletableFuture<>();
        world(level).loadChunkAsync(x, z, gen).whenComplete((ok, err) -> {
            if (err != null) out.completeExceptionally(NmsStorage.unwrap(err));
            else if (!ok) out.complete(null);
            else onOwner(level, x, z, () -> {
                try {
                    out.complete(level.getChunkSource().getChunkNow(x, z));
                } catch (Throwable t) {
                    out.completeExceptionally(t);
                }
            });
        });
        return out;
    }

    /** EMPTY 단계: 올라와 있으면 그 청크, 아니면 저장된 내용 또는 빈 청크(null 이 아니다). */
    private static CompletableFuture<ChunkAccess> stored(ServerLevel level, int x, int z) {
        World w = world(level);
        CompletableFuture<ChunkAccess> out = new CompletableFuture<>();
        NmsChunks.bridge().storedChunk(w, x, z).whenComplete((s, err) -> {
            if (err != null) {
                out.completeExceptionally(NmsStorage.unwrap(err));
            } else if (s.loaded()) {
                full(level, x, z, false).whenComplete((c, e) -> {
                    if (e != null) out.completeExceptionally(NmsStorage.unwrap(e));
                    else if (c != null) out.complete(c);
                    else stored(level, x, z).whenComplete((c2, e2) -> { if (e2 != null) out.completeExceptionally(e2); else out.complete(c2); });   // 그 사이 내렸다
                });
            } else {
                onPrimary(level, () -> {
                    try {
                        out.complete(s.view() == null ? new FurnaceUngeneratedChunk(w, x, z)
                                : new ImposterProtoChunk(LevelChunk.furnaceStored(level, x, z, s.view()), false));
                    } catch (Throwable t) {
                        out.completeExceptionally(t);
                    }
                }).exceptionally(t -> {
                    out.completeExceptionally(t);   // 서버가 멈추는 중
                    return null;
                });
            }
        });
        return out;
    }

    /**
     * moonrise {@code ChunkTaskScheduler.scheduleChunkLoad}: 끝나면 onComplete 를 부른다(null 이면 부르지 않는다). addTicket 이 거짓이면 Paper 처럼 불러오지 않고
     * 지금 올라와 있는 청크(없으면 null)를 준다. 실패하면 Paper 처럼 오류를 남기고, EMPTY 는 빈 청크·그 밖은 null 을 준다.
     */
    public static void schedule(ServerLevel level, int x, int z, boolean gen, ChunkStatus status, boolean addTicket, Consumer<ChunkAccess> onComplete) {
        java.util.Objects.requireNonNull(status, "status");
        CompletableFuture<ChunkAccess> f = addTicket || NmsChunks.bridge().isLoaded(world(level), x, z)
                ? load(level, x, z, status, gen && addTicket) : CompletableFuture.completedFuture(null);
        f.whenComplete((c, err) -> {
            if (err == null && c instanceof LevelChunk) {
                onOwner(level, x, z, () -> deliver(level, x, z, c, onComplete));
                return;
            }
            if (err == null && addTicket) {
                deliver(level, x, z, c, onComplete);
                return;
            }
            if (err != null) failed(level, x, z, err);
            onPrimary(() -> deliver(level, x, z, err != null && status == ChunkStatus.EMPTY ? new FurnaceUngeneratedChunk(world(level), x, z) : null, onComplete));
        });
    }

    private static final java.util.concurrent.atomic.AtomicLong AWAITS = new java.util.concurrent.atomic.AtomicLong();

    /** Paper {@code ServerLevel.loadChunksAsync}: 네모 안의 청크를 모두 불러온 뒤 onLoad 를 한 번 부른다. */
    public static void loadAll(ServerLevel level, int minX, int maxX, int minZ, int maxZ, ChunkStatus status,
                               ca.spottedleaf.concurrentutil.executor.standard.PrioritisedExecutor.Priority priority, Consumer<java.util.List<ChunkAccess>> onLoad) {
        int required = (maxX - minX + 1) * (maxZ - minZ + 1);
        int ticketLevel = net.minecraft.server.level.ChunkLevel.byStatus(status);   // 33 + 그 단계의 거리
        Long id = AWAITS.getAndIncrement();
        var manager = level.chunkTaskScheduler.chunkHolderManager;
        java.util.List<ChunkAccess> loaded = new java.util.ArrayList<>();
        int[] done = {0};
        Consumer<ChunkAccess> each = chunk -> {
            if (chunk != null) manager.addTicketAtLevel(net.minecraft.server.level.TicketType.FUTURE_AWAIT, chunk.getPos(), ticketLevel, id);
            synchronized (loaded) {
                if (chunk != null) loaded.add(chunk);
                if (++done[0] != required) return;
            }
            try {
                onLoad.accept(java.util.Collections.unmodifiableList(loaded));
            } finally {
                for (ChunkAccess c : loaded) {
                    var pos = c.getPos();
                    manager.addTicketAtLevel(net.minecraft.server.level.TicketType.UNKNOWN, pos, ticketLevel, pos);
                    manager.removeTicketAtLevel(net.minecraft.server.level.TicketType.FUTURE_AWAIT, pos, ticketLevel, id);
                }
            }
        };
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) io.papermc.paper.chunk.system.ChunkSystem.scheduleChunkLoad(level, x, z, status, true, priority, each);
        }
    }

    /**
     * moonrise {@code ChunkTaskScheduler.scheduleTickingState}: 청크가 그 틱 단계(FULL·BLOCK_TICKING·ENTITY_TICKING)가 되면 onComplete 를 부른다. 바닐라처럼 틱 단계는 둘레
     * 1·2 칸이 다 올라와야 하므로 둘레까지 올린다. addTicket 이면 부르는 동안 그 단계의 티켓을 쥔다.
     */
    public static void scheduleTicking(ServerLevel level, int x, int z, FullChunkStatus toStatus, boolean addTicket, Consumer<LevelChunk> onComplete) {
        int ring = switch (toStatus) {
            case INACCESSIBLE -> throw new IllegalArgumentException("Cannot wait for INACCESSIBLE status");
            case FULL -> 0;
            case BLOCK_TICKING -> 1;
            case ENTITY_TICKING -> 2;
        };
        if (!addTicket) {
            var holder = level.getChunkSource().chunkMap.getVisibleChunkIfPresent(net.minecraft.world.level.ChunkPos.asLong(x, z));
            if (holder == null) onPrimary(() -> deliver(level, x, z, null, onComplete));
            else full(level, x, z, false).whenComplete((c, err) -> onOwner(level, x, z, () -> {
                if (err != null) failed(level, x, z, err);
                deliver(level, x, z, c != null && c.getFullStatus().isOrAfter(toStatus) ? c : null, onComplete);
            }));
            return;
        }
        World w = world(level);
        var pos = new net.minecraft.world.level.ChunkPos(x, z);
        Long id = TICKET_IDS.getAndIncrement();
        NmsTickets.add(level, LOAD_TICKET, pos, 33 - ring, id);
        CompletableFuture<?>[] around = new CompletableFuture<?>[(2 * ring + 1) * (2 * ring + 1)];
        int n = 0;
        for (int dx = -ring; dx <= ring; dx++) for (int dz = -ring; dz <= ring; dz++) around[n++] = w.loadChunkAsync(x + dx, z + dz, true);
        CompletableFuture.allOf(around).thenCompose(v -> full(level, x, z, true)).whenComplete((c, err) -> onOwner(level, x, z, () -> {
            try {
                if (err != null) failed(level, x, z, err);
                deliver(level, x, z, c, onComplete);
            } finally {
                NmsTickets.remove(level, LOAD_TICKET, pos, 33 - ring, id);
            }
        }));
    }

    /**
     * 주인 스레드면 바로, 아니면 주인에게 넘겨 돌린다. 이어 붙이기 전에 앞 단계가 먼저 끝나면 뒤 단계는 부른 스레드에서 돌고, 그 스레드에서는
     * 방금 올라온 청크의 공개본이 아직 없어 "없음"으로 보인다.
     */
    private static void onOwner(ServerLevel level, int x, int z, Runnable task) {
        if (io.papermc.paper.util.TickThread.isTickThreadFor(level, x, z)) task.run();
        else runAtChunk(level, x, z, task);
    }

    /** 그 청크의 주인 region 스레드에서 돌린다(moonrise {@code scheduleChunkTask} — Paper 는 주 스레드). */
    public static void runAtChunk(ServerLevel level, int x, int z, Runnable task) {
        world(level).scheduler(new BlockPos(x << 4, 0, z << 4)).execute(task);
    }

    private static <C extends ChunkAccess> void deliver(ServerLevel level, int x, int z, C chunk, Consumer<? super C> onComplete) {
        if (onComplete == null) return;
        try {
            onComplete.accept(chunk);
        } catch (Throwable t) {   // Paper 도 부른 쪽 예외를 기록하고 이어 간다
            LoggerFactory.getLogger("FurnaceCompat").error(CompatLang.t("compat.chunk-load.callback-failed", x, z, level.getWorld().getName()), t);
        }
    }

    static void failed(ServerLevel level, int x, int z, Throwable err) {
        LoggerFactory.getLogger("FurnaceCompat").error(CompatLang.t("compat.chunk-load.failed", x, z, level.getWorld().getName()), NmsStorage.unwrap(err));
    }

    /** 전역 스레드의 주 스레드 구간에서 돌린다. */
    static CompletableFuture<Void> onPrimary(Runnable task) {
        return Furnace.server().scheduler().global().execute(() -> {
            try (var primary = PrimaryThread.enter()) {
                task.run();
            }
        });
    }

    /** 바닐라처럼 그 레벨의 청크 공급원 실행기에서 돌린다 — 그 실행기로 기다리는 쪽(managedBlock)이 스스로 돌릴 수 있다. */
    private static CompletableFuture<Void> onPrimary(ServerLevel level, Runnable task) {
        try {
            return CompletableFuture.runAsync(task, level.getChunkSource().mainThreadProcessor);
        } catch (RuntimeException stopping) {
            return CompletableFuture.failedFuture(stopping);
        }
    }

    private static World world(ServerLevel level) { return level.getWorld().furnaceHandle(); }
}

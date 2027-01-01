package io.papermc.paper.util;

import io.papermc.paper.math.BlockPosition;
import io.papermc.paper.math.FinePosition;
import io.papermc.paper.math.Position;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Location;
import org.domi.furnace.compat.thread.PrimaryThread;

/**
 * Paper 내부 도우미(N2b-6 — 플러그인이 쓰는 것만, 2026-12-17 에 Paper 1.21.1 의 공개 멤버 전부로 넓힘).
 * {@link #MAIN_EXECUTOR} 는 Paper 에서 주 스레드에 맡기는 실행기 — Furnace 는 전역 스레드에서 돌린다(Bukkit 주 스레드 작업과 같은 곳).
 * Paper 의 "주 스레드 대기열"(MinecraftServer#processQueue)은 Furnace 에 없으므로 전역 스레드로 넘기고 기다린다.
 */
public final class MCUtil {

    private MCUtil() {}

    public static final Executor MAIN_EXECUTOR = task -> {
        if (!isMainThread()) org.domi.furnace.api.Furnace.server().scheduler().global().execute(PrimaryThread.marked(task));
        else task.run();
    };

    private static final java.util.concurrent.atomic.AtomicInteger ASYNC_ID = new java.util.concurrent.atomic.AtomicInteger();

    /** Paper 는 비동기 작업용 풀을 둔다(스레드 2~, 데몬). 이름·형식만 같게. */
    public static final ThreadPoolExecutor asyncExecutor = new ThreadPoolExecutor(
            0, 2, 60L, java.util.concurrent.TimeUnit.SECONDS, new java.util.concurrent.LinkedBlockingQueue<>(),
            r -> {
                Thread t = new Thread(r, "Paper Async Task Handler Thread - " + ASYNC_ID.incrementAndGet());
                t.setDaemon(true);
                return t;
            });

    /** Paper 와 같은 나선(바이트코드 그대로): 가운데 칸 먼저, 반지름 r 마다 (−r,r) 에서 시작해 한 칸씩 돌며 맞은편 칸과 쌍으로 넣는다. */
    public static List<ChunkPos> getSpiralOutChunks(BlockPos blockposition, int radius) {
        List<ChunkPos> list = new ArrayList<>();
        list.add(new ChunkPos(blockposition.getX() >> 4, blockposition.getZ() >> 4));
        for (int r = 1; r <= radius; r++) {
            int x = -r;
            int z = r;
            // 바닐라 식 가장자리 걷기: x 가 r 에 닿을 때까지 오른쪽, 그다음 z 를 내린다
            while (x <= r && z > -r) {
                list.add(new ChunkPos((blockposition.getX() + (x << 4)) >> 4, (blockposition.getZ() + (z << 4)) >> 4));
                list.add(new ChunkPos((blockposition.getX() - (x << 4)) >> 4, (blockposition.getZ() - (z << 4)) >> 4));
                if (x < r) {
                    x++;
                } else {
                    z--;
                }
            }
        }
        return list;
    }

    public static <T> CompletableFuture<T> ensureMain(CompletableFuture<T> future) {
        return future.thenApplyAsync(r -> r, MAIN_EXECUTOR);
    }

    public static <T> void thenOnMain(CompletableFuture<T> future, Consumer<T> consumer) {
        future.thenAcceptAsync(consumer, MAIN_EXECUTOR);
    }

    public static <T> void thenOnMain(CompletableFuture<T> future, BiConsumer<T, Throwable> consumer) {
        future.whenCompleteAsync(consumer, MAIN_EXECUTOR);
    }

    /** Paper: 서버 주 스레드인가. Furnace: 표시된 "주 스레드" 구간이거나 전역 스레드(Bukkit.isPrimaryThread 와 같다). */
    public static boolean isMainThread() {
        return PrimaryThread.isPrimary();
    }

    public static void ensureMain(Runnable run) {
        ensureMain(null, run);
    }

    public static void ensureMain(String reason, Runnable run) {
        if (!isMainThread()) {
            if (reason != null) {
                org.slf4j.LoggerFactory.getLogger("MinecraftServer").warn("Asynchronous " + reason + "!", new IllegalStateException());
            }
            org.domi.furnace.api.Furnace.server().scheduler().global().execute(PrimaryThread.marked(run));
            return;
        }
        run.run();
    }

    public static <T> T ensureMain(Supplier<T> run) {
        return ensureMain(null, run);
    }

    /** 주 스레드가 아니면 전역 스레드로 넘기고 결과를 기다린다(Paper 는 대기열 + Waitable, 예외는 경고 뒤 null). */
    public static <T> T ensureMain(String reason, Supplier<T> run) {
        if (!isMainThread()) {
            if (reason != null) {
                org.slf4j.LoggerFactory.getLogger("MinecraftServer").warn("Asynchronous " + reason + "!", new IllegalStateException());
            }
            CompletableFuture<T> waitable = new CompletableFuture<>();
            org.domi.furnace.api.Furnace.server().scheduler().global().execute(PrimaryThread.marked(() -> {
                try {
                    waitable.complete(run.get());
                } catch (Throwable t) {
                    waitable.completeExceptionally(t);
                }
            }));
            try (var waiting = org.domi.furnace.api.concurrent.GlobalWait.begin()) {
                return waitable.get();
            } catch (InterruptedException | java.util.concurrent.ExecutionException e) {
                org.slf4j.LoggerFactory.getLogger("MinecraftServer").warn("Encountered exception", e);
                return null;
            }
        }
        return run.get();
    }

    public static double distance(double x1, double y1, double z1, double x2, double y2, double z2) {
        return Math.sqrt(distanceSq(x1, y1, z1, x2, y2, z2));
    }

    public static double distanceSq(double x1, double y1, double z1, double x2, double y2, double z2) {
        return (x1 - x2) * (x1 - x2) + (y1 - y2) * (y1 - y2) + (z1 - z2) * (z1 - z2);
    }

    public static Location toLocation(Level world, double x, double y, double z) {
        return new Location(world.getWorld(), x, y, z);
    }

    public static Location toLocation(Level world, BlockPos pos) {
        return new Location(world.getWorld(), pos.getX(), pos.getY(), pos.getZ());
    }

    public static BlockPos toBlockPosition(Location loc) {
        return new BlockPos(loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
    }

    public static BlockPos toBlockPos(Position pos) {
        return new BlockPos(pos.blockX(), pos.blockY(), pos.blockZ());
    }

    public static FinePosition toPosition(Vec3 vec) {
        return Position.fine(vec.x, vec.y, vec.z);
    }

    public static BlockPosition toPosition(Vec3i vec) {
        return Position.block(vec.getX(), vec.getY(), vec.getZ());
    }

    public static Vec3 toVec3(Position pos) {
        return new Vec3(pos.x(), pos.y(), pos.z());
    }

    public static boolean isEdgeOfChunk(BlockPos pos) {
        final int modX = pos.getX() & 15;
        final int modZ = pos.getZ() & 15;
        return (modX == 0 || modX == 15 || modZ == 0 || modZ == 15);
    }

    public static void scheduleAsyncTask(Runnable run) {
        asyncExecutor.execute(run);
    }
}

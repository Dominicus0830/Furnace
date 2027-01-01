// 플러그인이 따로 돌리는 스레드(비동기 작업·자체 스레드 풀)의 엔티티 읽기를 소유 region 스레드에 부탁하고 잠깐 기다린다.
// Paper 는 이런 읽기가 곧바로 되므로(틱 스레드 검사 없음) 플러그인(LevelledMobs 이름표 등)이 그대로 부른다.
// 규칙: ① 읽기만(바꾸기는 지금처럼 거절하거나 예약) ② region·전역 틱 스레드는 절대 기다리지 않는다(서로 기다리는 교착)
// ③ 상한 안에 답이 없으면 지금처럼 ThreadOwnershipException — 소유 region 이 이 스레드를 기다리는 중이어도 상한 뒤에 풀린다.
package org.domi.furnace.compat.paper;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;
import org.domi.furnace.api.concurrent.ThreadOwnershipException;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.compat.CompatInternals;
import org.domi.furnace.compat.nms.NmsChunks;
import org.domi.furnace.compat.thread.PrimaryThread;

public final class OwnerReads {

    /** 기다리는 상한(ms). 읽기 하나는 region 이 쉬는 틈에 바로 돌므로 보통 한 틱 안에 온다. */
    public static final long WAIT_MILLIS = Long.getLong("furnace.plugin-read-wait-millis", 1000L);

    private static final System.Logger LOG = System.getLogger("FurnaceCompat");
    private static final Object MOVED = new Object();
    private static final Object ABANDONED = new Object();
    /** 시간 초과 경고는 10초에 한 번만. */
    private static final long WARN_GAP_NANOS = TimeUnit.SECONDS.toNanos(10);
    private static final AtomicLong LAST_WARN = new AtomicLong(System.nanoTime() - WARN_GAP_NANOS);

    /** 예약해 두고 아직 안 돈 쓰기(엔티티별 마지막 것). 이 동안의 읽기는 같은 대기열 뒤에 서야 방금 쓴 값이 읽힌다. */
    private static final ConcurrentHashMap<UUID, CompletableFuture<?>> WRITES = new ConcurrentHashMap<>();

    private OwnerReads() {}

    /** 소유 스레드로 예약한 쓰기를 알린다. */
    public static void written(Entity handle, CompletableFuture<?> write) {
        if (write.isDone()) return;
        UUID id = handle.uniqueId();
        WRITES.put(id, write);
        write.whenComplete((v, e) -> WRITES.remove(id, write));
    }

    /** 이 스레드의 읽기를 소유 스레드에 부탁해야 하고, 기다려도 되는가. */
    public static boolean needed(Entity handle) {
        // 플레이어는 핸들이 곧 값이고 영속 데이터도 서버가 잠가 두어 어느 스레드에서나 읽는다
        return !(handle instanceof org.domi.furnace.api.entity.Player) && !handle.isOwnedByCurrentThread() && !PrimaryThread.isPrimary() && !org.domi.furnace.api.Furnace.server().scheduler().isTickThread();
    }

    /** read 를 그 엔티티의 소유 스레드에서 돌린 값. {@link #needed} 인 스레드에서만 부른다. read 는 아무것도 바꾸지 않아야 한다. */
    public static <T> T call(Entity handle, String what, Supplier<T> read) {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(WAIT_MILLIS);
        AtomicBoolean abandoned = new AtomicBoolean();
        Supplier<Object> task = () -> abandoned.get() ? ABANDONED : handle.isOwnedByCurrentThread() ? read.get() : MOVED;
        var at = handle.location();
        var world = Compat.furnace().world(at.world());
        Object r = MOVED;
        if (world != null && !WRITES.containsKey(handle.uniqueId())) {
            // 주인 region 이 쉬고 있으면 다음 틱을 기다리지 않고 돈다
            r = await(NmsChunks.bridge().submitAwaited(world, (int) Math.floor(at.x()), (int) Math.floor(at.y()), (int) Math.floor(at.z()), task),
                    handle, what, deadline, abandoned);
        }
        if (r == MOVED) {   // 핸들이 아는 자리의 region 이 주인이 아니거나 앞선 쓰기가 남았다 — 엔티티를 따라가는 대기열(다음 틱, 넣은 차례대로)
            CompletableFuture<Object> f = CompatInternals.get().withEntity(handle, Object.class, ignored -> task.get());
            try {
                r = await(f, handle, what, deadline, abandoned);
            } catch (IllegalStateException gone) {   // 그 사이 사라졌다 — 주인 없이 읽으면 "없음" 값이 나온다
                if (handle.isOwnedByCurrentThread()) return read.get();
                throw gone;
            }
        }
        if (r == MOVED) throw refused(handle, what, "it moved to another region while waiting");
        @SuppressWarnings("unchecked") T t = (T) r;
        return t;
    }

    private static Object await(CompletableFuture<?> f, Entity handle, String what, long deadline, AtomicBoolean abandoned) {
        try {
            return f.get(Math.max(1, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
        } catch (InterruptedException e) {
            abandoned.set(true);
            Thread.currentThread().interrupt();
            throw refused(handle, what, "interrupted while waiting");
        } catch (ExecutionException e) {
            if (e.getCause() instanceof RuntimeException re) throw re;
            if (e.getCause() instanceof Error error) throw error;
            throw new IllegalStateException(e.getCause());
        } catch (TimeoutException e) {
            abandoned.set(true);
            warn(handle, what);
            throw refused(handle, what, "the owning region thread did not answer within " + WAIT_MILLIS
                    + " ms (it is lagging, or it is itself waiting for this thread)");
        }
    }

    private static ThreadOwnershipException refused(Entity handle, String what, String why) {
        return new ThreadOwnershipException(what + ": cannot read entity " + handle.type() + " " + handle.uniqueId() + " from thread "
                + Thread.currentThread().getName() + " - " + why + ". Read it inside an entityScheduler() task instead.");
    }

    private static void warn(Entity handle, String what) {
        long now = System.nanoTime(), last = LAST_WARN.get();
        if (now - last < WARN_GAP_NANOS || !LAST_WARN.compareAndSet(last, now)) return;
        LOG.log(System.Logger.Level.WARNING, org.domi.furnace.compat.i18n.CompatLang.t("compat.plugin-read-timeout",
                what, handle.type(), Thread.currentThread().getName(), WAIT_MILLIS));
    }
}

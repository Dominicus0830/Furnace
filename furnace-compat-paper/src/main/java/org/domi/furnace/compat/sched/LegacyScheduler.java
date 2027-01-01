// Bukkit BukkitScheduler 의 의미를 Furnace 스케줄러 위에 옮긴 것(CraftScheduler 를 따른다).
//
//  - "동기(sync)" 작업은 전역 스레드에서 돈다(주 스레드 대역). 옛 플러그인은 정적 필드·비스레드 안전 컬렉션을 주 스레드 하나가 쓴다고 믿으므로,
//    region 스레드에 나누지 않고 전역 하나에 줄 세운다. 동기 작업 안에서는 PrimaryThread 가 표시된다.
//    블록·엔티티처럼 region 이 가진 상태를 만지는 일은 H3 의 어댑터가 소유 region 으로 넘긴다 — 여기서는 스레드를 고른다.
//  - CraftScheduler 처럼 자기 대기열(nextRun, 번호 순)과 자기 틱 수를 갖고, 전역에 건 박동(heartbeat) 하나가 틱마다 비운다.
//    그래서 모든 옛 작업이 한 박자를 공유하고, 같은 틱 안의 순서가 Bukkit 과 같으며(반복 작업은 처음 만든 순서를 지킨다),
//    작업 안에서 runTask 를 하면 같은 틱에 이어서 돈다. 반복 작업의 다음 회차는 이번 비움이 끝난 뒤 들어간다.
//    운영 서버에서 박동의 간격은 서버의 전역 지연(벽시계 50ms, 느리면 밀림)을 따르고, 시험 서버에서는 tick() 한 번이 한 박동이다.
//  - 비동기 작업은 자기 대기열을 따로 갖고, 박동은 "이번 틱" 메시지를 관리 스레드("Craft Async Scheduler Management Thread", 하나)에 보낼 뿐이다 —
//    대기열을 비우고 풀로 넘기는 일은 관리 스레드가 한다(Paper Improved-Async-Task-Scheduler: 전역 스레드는 비동기 작업의 정리·스레드 만들기를 안 한다).
//    박동은 비동기 메시지를 동기 대기열 비우기보다 먼저 보낸다(CraftScheduler.mainThreadHeartbeat 순서) — 그래서 동기 작업이 같은 틱에 건 비동기 작업은 다음 틱에 돈다.
//    풀은 Paper 1.21.1 CraftAsyncScheduler 와 같은 모양이다: 코어 4·최대 무제한·30초 놀면 정리·대기열 없음(SynchronousQueue), 스레드 이름
//    "Craft Scheduler Thread - N", 작업이 도는 동안은 "… - 플러그인이름"(Name-craft-scheduler-threads-according-to-the-plugin).
//    JDK 21 의 가상 스레드는 synchronized 안에서 소켓·파일을 기다리면 운반 스레드를 붙잡으므로(옛 JDBC·풀 라이브러리가 그렇다)
//    기본은 플랫폼 스레드 풀이고, 서버 옵션 plugins.compat.scheduler.async-threads=virtual 이면 가상 스레드("Craft Scheduler Virtual Thread - N")를 쓴다.
//  - 취소된 비동기 작업도 몸통이 끝나기 전까지는 "일하는 중"이다(CraftAsyncTask.cancel0 는 일꾼이 있으면 runners 에서 안 뺀다) —
//    getActiveWorkers·isCurrentlyRunning 이 그렇게 보고, 종료 때 {@link #awaitAsyncWorkers} 가 이것을 기다린다.
//  - 인자 규칙은 CraftScheduler 와 같다: 지연 < 0 은 0, 주기 0 은 1, 주기 < -1 은 -1(반복 없음). 지연 0 과 1 은 둘 다 다음 틱.
//  - 작업이 예외를 던져도 반복은 이어지고(로그 한 줄), 플러그인이 꺼지면 그 플러그인의 작업은 모두 취소된다.
package org.domi.furnace.compat.sched;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.Callable;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.profiler.PluginProfiler;
import org.domi.furnace.api.profiler.Timing;
import org.domi.furnace.api.sched.ScheduledTask;
import org.domi.furnace.compat.thread.PrimaryThread;

public final class LegacyScheduler {

    /** CraftTask.NO_REPEATING. */
    private static final long NO_REPEATING = -1L;

    /** 서버 옵션 키: platform(기본) | virtual. */
    public static final String ASYNC_THREADS_OPTION = "plugins.compat.scheduler.async-threads";
    /** Paper 의 CraftAsyncScheduler 풀 크기(코어 스레드 수). */
    static final int POOL_CORE_THREADS = 4;
    static final long POOL_KEEP_ALIVE_SECONDS = 30;
    /** Paper 의 비동기 관리 스레드 이름. */
    public static final String MANAGEMENT_THREAD_NAME = "Craft Async Scheduler Management Thread";

    /** 서버 로그(플러그인 접두 없음). */
    private static final org.slf4j.Logger SERVER_LOG = org.slf4j.LoggerFactory.getLogger("Furnace");

    private final Furnace server;
    /** 비동기 작업을 돌릴 곳. */
    private final Executor asyncPool;
    /** 우리가 만든 플랫폼 풀(virtual 이면 null). */
    private final ThreadPoolExecutor ownedPool;
    /** virtual 옵션일 때 우리가 만든 가상 스레드 실행기(platform 이면 null). */
    private final java.util.concurrent.ExecutorService virtualPool;
    private final AtomicInteger ids = new AtomicInteger();
    private final Map<Integer, Task> tasks = new ConcurrentHashMap<>();
    /** 몸통이 도는 중인 비동기 작업(취소됐어도 끝나기 전까지 남는다). */
    private final Map<Integer, Task> asyncRunning = new ConcurrentHashMap<>();
    private final PluginTaskBook<Task> book = new PluginTaskBook<>(Task::cancel);
    /**
     * 동기 대기열: (다음 실행 틱, 번호) 순. queue 의 모니터로 보호한다. 취소한 작업을 바로 빼려고 힙이 아니라 트리다
     * (Paper 도 다음 틱에 뺀다) — 남겨 두면 긴 지연을 걸고 취소하는 플러그인(전투 시간 재기 등)의 작업과 그것이 쥔 플레이어가 원래 돌 틱까지 남는다.
     * nextRun 은 대기열 밖에서만 바꾼다.
     */
    private final TreeSet<Task> queue = new TreeSet<>(
            Comparator.<Task>comparingLong(t -> t.nextRun).thenComparingInt(t -> t.id));
    /** 비동기 대기열(CraftAsyncScheduler.pending): 관리 스레드가 비운다. asyncQueue 의 모니터로 보호한다. */
    private final TreeSet<Task> asyncQueue = new TreeSet<>(
            Comparator.<Task>comparingLong(t -> t.nextRun).thenComparingInt(t -> t.id));
    /** CraftAsyncScheduler.management: 비동기 대기열을 비우고 풀로 넘기는 스레드 하나. */
    private final ExecutorService management = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, MANAGEMENT_THREAD_NAME);
        t.setDaemon(true);
        return t;
    });
    /** 마지막으로 돈 박동의 틱(처음은 0). 새 작업의 nextRun = tick + 지연 이라 지연 0·1 은 다음 박동에 돈다. */
    private volatile long tick;
    private final java.util.function.BooleanSupplier hold;
    private final ScheduledTask heartbeat;

    public LegacyScheduler(Furnace server) { this(server, () -> false); }

    /**
     * hold 가 참인 동안 박동은 틱을 세지도 작업을 돌리지도 않는다 — 서버 시작 중(STARTUP 플러그인을 켠 뒤 스폰 청크를 준비하는 동안)에는
     * Paper 처럼 BukkitScheduler 가 서지 않고, 시작이 끝난 첫 서버 틱부터 센다(CraftScheduler.mainThreadHeartbeat 는 tickServer 에서만 불린다).
     */
    public LegacyScheduler(Furnace server, java.util.function.BooleanSupplier hold) {
        this.server = server;
        this.hold = hold;
        if ("virtual".equalsIgnoreCase(org.domi.furnace.compat.CompatOptions.get(server, ASYNC_THREADS_OPTION))) {
            this.ownedPool = null;
            // 서버의 asyncExecutor 는 plugins.async-threads(기본 platform, T-034)를 따르므로 이 옵션의 가상 스레드는 여기서 따로 만든다
            this.virtualPool = java.util.concurrent.Executors.newThreadPerTaskExecutor(Thread.ofVirtual().name("Craft Scheduler Virtual Thread - ", 0).factory());
            this.asyncPool = virtualPool;
        } else {
            this.virtualPool = null;
            this.ownedPool = newPlatformPool();
            this.asyncPool = ownedPool;
        }
        this.heartbeat = server.scheduler().global().runAtFixedRate(this::heartbeat, 1, 1);
    }

    /**
     * Paper 의 CraftAsyncScheduler 풀: 코어 4(놀면 정리), 최대 무제한, 대기열 없음 — 일이 들어올 때 놀고 있는 스레드가 없으면 새 스레드를 연다.
     * 스레드는 데몬이다(Paper 는 아니지만 Furnace 는 멈춘 작업이 JVM 종료를 붙잡지 않게 한다 — 종료 때는 5초만 기다리고 닉 로그를 남긴다).
     */
    private static ThreadPoolExecutor newPlatformPool() {
        AtomicInteger n = new AtomicInteger();
        ThreadPoolExecutor ex = new ThreadPoolExecutor(POOL_CORE_THREADS, Integer.MAX_VALUE, POOL_KEEP_ALIVE_SECONDS, TimeUnit.SECONDS,
                new SynchronousQueue<>(), r -> {
                    Thread t = new Thread(r, "Craft Scheduler Thread - " + n.getAndIncrement());   // Guava %d 처럼 0부터
                    t.setDaemon(true);
                    return t;
                });
        ex.allowCoreThreadTimeOut(true);
        ex.prestartAllCoreThreads();
        return ex;
    }

    /** 비동기 작업이 도는 스레드 풀이 플랫폼 스레드 풀인가(시험·진단용). */
    public boolean usesPlatformThreads() { return ownedPool != null; }

    /** 박동을 멈추고 남은 작업을 모두 취소한다(서버 쪽 소유자가 닫을 때). 돌고 있는 비동기 작업은 끝까지 간다(인터럽트 없음). */
    public void close() {
        heartbeat.cancel();
        management.shutdown();   // 이미 받은 "이번 틱" 은 마저 비우고(닫힌 풀에 넘기려던 작업은 취소된다), 새 메시지는 안 받는다
        if (ownedPool != null) ownedPool.shutdown();
        if (virtualPool != null) virtualPool.shutdown();
        List<Task> all;
        synchronized (queue) {
            all = new ArrayList<>(tasks.values());
            queue.clear();
        }
        synchronized (asyncQueue) {
            asyncQueue.clear();
        }
        for (Task t : all) t.cancel();
    }

    // ---- 예약

    /** 다음 틱에 동기 실행. */
    public LegacyTask runTask(FurnacePlugin plugin, Runnable task) { return schedule(plugin, task, true, 0, NO_REPEATING, null); }

    public LegacyTask runTaskLater(FurnacePlugin plugin, Runnable task, long delayTicks) {
        return schedule(plugin, task, true, delayTicks, NO_REPEATING, null);
    }

    public LegacyTask runTaskTimer(FurnacePlugin plugin, Runnable task, long delayTicks, long periodTicks) {
        return schedule(plugin, task, true, delayTicks, periodTicks, null);
    }

    public LegacyTask runTaskAsynchronously(FurnacePlugin plugin, Runnable task) { return schedule(plugin, task, false, 0, NO_REPEATING, null); }

    public LegacyTask runTaskLaterAsynchronously(FurnacePlugin plugin, Runnable task, long delayTicks) {
        return schedule(plugin, task, false, delayTicks, NO_REPEATING, null);
    }

    public LegacyTask runTaskTimerAsynchronously(FurnacePlugin plugin, Runnable task, long delayTicks, long periodTicks) {
        return schedule(plugin, task, false, delayTicks, periodTicks, null);
    }

    /** 번호만 돌려주는 옛 이름들(Bukkit 은 실패 때 -1 을 돌려주지만 검증 실패는 예외다). */
    public int scheduleSyncDelayedTask(FurnacePlugin plugin, Runnable task, long delayTicks) { return runTaskLater(plugin, task, delayTicks).taskId(); }

    public int scheduleSyncDelayedTask(FurnacePlugin plugin, Runnable task) { return runTask(plugin, task).taskId(); }

    public int scheduleSyncRepeatingTask(FurnacePlugin plugin, Runnable task, long delayTicks, long periodTicks) {
        return runTaskTimer(plugin, task, delayTicks, periodTicks).taskId();
    }

    public int scheduleAsyncDelayedTask(FurnacePlugin plugin, Runnable task, long delayTicks) {
        return runTaskLaterAsynchronously(plugin, task, delayTicks).taskId();
    }

    public int scheduleAsyncDelayedTask(FurnacePlugin plugin, Runnable task) { return runTaskAsynchronously(plugin, task).taskId(); }

    public int scheduleAsyncRepeatingTask(FurnacePlugin plugin, Runnable task, long delayTicks, long periodTicks) {
        return runTaskTimerAsynchronously(plugin, task, delayTicks, periodTicks).taskId();
    }

    /**
     * 다음 틱에 전역(주) 스레드에서 호출하고 결과를 future 로 받는다. 이미 주 스레드에서 get() 으로 기다리면 교착이므로(Bukkit 도 같다)
     * 주 스레드에서는 부르지 말고 바로 호출한다. 작업이 취소되면(플러그인이 꺼짐) future 는 취소된다.
     */
    public <T> Future<T> callSyncMethod(FurnacePlugin plugin, Callable<T> call) {
        if (call == null) throw new IllegalArgumentException("Task cannot be null");
        SyncFuture<T> future = new SyncFuture<>(server);
        future.task = (Task) schedule(plugin, () -> {
            try {
                future.complete(call.call());
            } catch (Throwable t) {
                future.completeExceptionally(t);
            }
        }, true, 0, NO_REPEATING, () -> future.completeExceptionally(new CancellationException("task cancelled")), future);
        return future;
    }

    /** callSyncMethod 가 돌려준 future 의 작업(그 밖의 future 면 IllegalArgumentException). */
    public static LegacyTask taskOf(Future<?> future) {
        if (future instanceof SyncFuture<?> f) return f.task;
        throw new IllegalArgumentException("not a callSyncMethod future");
    }

    /** CraftFuture 처럼: 아직 안 돈 callable 은 cancel 하면 돌지 않는다. 이미 돌기 시작했으면 false. */
    private static final class SyncFuture<T> extends CompletableFuture<T> {
        volatile Task task;
        /** 이 결과를 채우는 전역 스레드 — 거기서 기다리면 영영 끝나지 않는다(Bukkit 주 스레드가 callSyncMethod 결과를 기다리는 것과 같다). */
        private final org.domi.furnace.api.Furnace server;

        SyncFuture(org.domi.furnace.api.Furnace server) { this.server = server; }

        private void checkNotSelfWait() {
            if (org.domi.furnace.compat.thread.PrimaryThread.isGlobalThread(server) && !isDone()) {
                throw new IllegalStateException("Waiting on the global (primary) thread for the result of a sync task would block forever, because that thread has to run it. "
                        + "Run the task asynchronously and wait from another thread, or do the work directly");
            }
        }

        @Override
        public boolean cancel(boolean mayInterrupt) {
            Task t = task;
            if (isDone()) return false;
            if (t != null && !t.cancelUnclaimed()) return false;
            return super.cancel(mayInterrupt);
        }

        // 다른 스레드(region 스레드의 옛 리스너 등)가 막고 기다리는 동안 GlobalWait 표시 — 전역이 그 region 을 빌리려 하면 서로 기다리지 않고 곧바로 포기한다
        @Override
        public T get() throws InterruptedException, java.util.concurrent.ExecutionException {
            if (isDone()) return super.get();
            checkNotSelfWait();
            try (var m = org.domi.furnace.api.concurrent.GlobalWait.begin()) {
                return super.get();
            }
        }

        @Override
        public T get(long timeout, java.util.concurrent.TimeUnit unit)
                throws InterruptedException, java.util.concurrent.ExecutionException, java.util.concurrent.TimeoutException {
            if (isDone()) return super.get(timeout, unit);
            checkNotSelfWait();
            try (var m = org.domi.furnace.api.concurrent.GlobalWait.begin()) {
                return super.get(timeout, unit);
            }
        }

        @Override
        public T join() {
            if (isDone()) return super.join();
            checkNotSelfWait();
            try (var m = org.domi.furnace.api.concurrent.GlobalWait.begin()) {
                return super.join();
            }
        }
    }

    // ---- 조회·취소

    public void cancelTask(int taskId) {
        Task t = tasks.get(taskId);
        if (t != null) t.cancel();
    }

    /** 그 플러그인의 작업을 모두 취소한다(동기·비동기 모두). */
    public void cancelTasks(FurnacePlugin plugin) { book.cancelAll(plugin); }

    /** 지금 실행 중인가(반복 작업은 한 번 도는 동안만 true). */
    public boolean isCurrentlyRunning(int taskId) {
        Task t = tasks.get(taskId);
        if (t == null) t = asyncRunning.get(taskId);   // 취소됐어도 몸통이 아직 도는 비동기 작업
        return t != null && t.running.get() > 0;
    }

    /** 취소되지 않고 목록에 있는가(Bukkit 처럼 도는 중인 한 번 작업도 끝나기 전까지 true, 반복 작업은 취소 전까지 true). */
    public boolean isQueued(int taskId) {
        Task t = tasks.get(taskId);
        return t != null && !t.cancelled;
    }

    /** 대기 중이거나 반복 중인 작업(번호순). */
    public List<LegacyTask> pendingTasks() {
        List<LegacyTask> out = new ArrayList<>();
        for (Task t : tasks.values()) if (isQueued(t.id)) out.add(t);
        out.sort(Comparator.comparingInt(LegacyTask::taskId));
        return out;
    }

    /** 지금 비동기로 도는 작업과 그 스레드(회차가 겹치면 회차마다 하나). */
    /** 새 작업 번호 하나를 가져간다(Paper CraftScheduler#nextId). */
    public int nextId() { return ids.incrementAndGet(); }

    public List<Worker> activeWorkers() { return activeWorkers(p -> true); }

    /** 그 플러그인들이 만든 일꾼만. */
    public List<Worker> activeWorkers(java.util.function.Predicate<FurnacePlugin> owner) {
        List<Worker> out = new ArrayList<>();
        for (Task t : asyncRunning.values()) {   // 취소됐어도 몸통이 끝나기 전까지는 일꾼이다(CraftAsyncTask.cancel0)
            if (!owner.test(t.plugin)) continue;
            for (Thread th : t.asyncThreads) out.add(new Worker(t.id, t.plugin, th));
        }
        out.sort(Comparator.comparingInt(Worker::taskId));
        return out;
    }

    /**
     * 종료 때 비동기 일꾼이 끝나기를 기다린다(Paper Wait-for-Async-Tasks-during-shutdown): 100ms 마다 보고 최대 {@code maxMillis}.
     * 끝나지 않은 일꾼마다 "Nag author(s)" 오류를 서버 로그에 남기고(Paper 는 서버 로거 — 플러그인 접두 없음) 돌려준다.
     * 이 호출은 플러그인이 모두 꺼진 뒤에 부른다.
     *
     * @return 시간이 지나도 끝나지 않은 일꾼
     */
    public List<Worker> awaitAsyncWorkers(long maxMillis) {
        return awaitAsyncWorkers(maxMillis, msg -> SERVER_LOG.error(msg));
    }

    /** @param nag 남은 일꾼마다 한 줄씩 받는 곳(시험이 엿볼 수 있게) */
    public List<Worker> awaitAsyncWorkers(long maxMillis, java.util.function.Consumer<String> nag) {
        return awaitAsyncWorkers(p -> true, maxMillis, nag);
    }

    /**
     * 개발 모드 핫 리로드: 방금 끈 플러그인들의 비동기 일꾼이 끝나기를 같은 규칙(100ms 마다, 최대 {@code maxMillis}, 남으면 Nag — 문구는 Paper reload 의 것)으로 기다린다.
     * 호출한 스레드(전역)를 그동안 붙잡는다 — 일꾼이 callSyncMethod 로 전역을 기다리면 그 시간만큼 서로 기다리다 풀린다(개발 모드 한정).
     */
    public List<Worker> awaitAsyncWorkers(java.util.Collection<? extends FurnacePlugin> plugins, long maxMillis) {
        return awaitAsyncWorkers(plugins::contains, maxMillis, msg -> SERVER_LOG.error(msg), true);
    }

    public List<Worker> awaitAsyncWorkers(java.util.function.Predicate<FurnacePlugin> owner, long maxMillis,
                                          java.util.function.Consumer<String> nag) {
        return awaitAsyncWorkers(owner, maxMillis, nag, false);
    }

    /** @param reloading true 면 Paper CraftServer.reload 의 문구(종료 문구와 다르다) */
    public List<Worker> awaitAsyncWorkers(java.util.function.Predicate<FurnacePlugin> owner, long maxMillis,
                                          java.util.function.Consumer<String> nag, boolean reloading) {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(maxMillis);
        while (!activeWorkers(owner).isEmpty() && System.nanoTime() < deadline) {
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                // Paper 처럼 삼키고 마감까지 계속 센다. 표시를 다시 세우지 않는다 — 같은 종료 스레드의 뒤 단계(저장 대기)가 바로 중단되지 않게.
                // 리로드도 같다: 전역 스레드는 인터럽트되지 않고, 표시를 세우면 뒤의 jar 읽기·켜기가 깨질 수 있다
            }
        }
        List<Worker> overdue = activeWorkers(owner);
        for (Worker w : overdue) {
            FurnacePlugin plugin = w.owner();
            nag.accept(String.format(
                    "Nag author(s): '%s' of '%s' about the following: %s",
                    plugin.description().authors(), plugin.description().fullName(),
                    reloading
                            ? "This plugin is not properly shutting down its async tasks when it is being reloaded.  "
                                    + "This may cause conflicts with the newly loaded version of the plugin"
                            : "This plugin is not properly shutting down its async tasks when it is being shut down. "
                                    + "This task may throw errors during the final shutdown logs and might not complete before process dies."));
        }
        return overdue;
    }

    /** Paper BukkitScheduler.getMainThreadExecutor: 실행하면 다음 틱에 주(전역) 스레드에서 돈다. */
    public Executor mainThreadExecutor(FurnacePlugin plugin) {
        if (plugin == null) throw new IllegalArgumentException("Plugin cannot be null");
        return command -> {
            if (command == null) throw new IllegalArgumentException("Command cannot be null");
            runTask(plugin, command);
        };
    }

    /** Bukkit BukkitWorker. */
    public record Worker(int taskId, FurnacePlugin owner, Thread thread) {}

    // ---- 내부

    private LegacyTask schedule(FurnacePlugin plugin, Runnable runnable, boolean sync, long delay, long period, Runnable onCancel) {
        return schedule(plugin, runnable, sync, delay, period, onCancel, null);
    }

    /** syncCall: callSyncMethod 의 future — 대기열·작업 표에 넣기 전에 작업에 붙여 둔다(그 틈에 getPendingTasks 가 보통 작업으로 보지 않게). */
    private LegacyTask schedule(FurnacePlugin plugin, Runnable runnable, boolean sync, long delay, long period, Runnable onCancel, Future<?> syncCall) {
        if (plugin == null) throw new IllegalArgumentException("Plugin cannot be null");
        if (runnable == null) throw new IllegalArgumentException("Task cannot be null");
        if (!plugin.isEnabled()) throw new PluginDisabledException("Plugin attempted to register task while disabled");
        if (delay < 0L) delay = 0;
        if (period == 0L) period = 1L;
        else if (period < NO_REPEATING) period = NO_REPEATING;
        Task t = new Task(ids.incrementAndGet(), plugin, runnable, sync, period, onCancel, syncCall);
        tasks.put(t.id, t);
        book.add(plugin, t);
        TreeSet<Task> q = sync ? queue : asyncQueue;
        synchronized (q) {
            // 비동기는 지연 0 도 다음 틱(Paper 는 "이번 틱 비우기" 와 겹치면 같은 틱에 돌 수 있는 경합이 있지만, 여기서는 항상 다음 틱으로 못 박는다)
            t.nextRun = tick + (sync ? delay : Math.max(1L, delay));
            if (!t.cancelled) q.add(t);   // 표에 넣은 뒤 다른 스레드가 이미 취소했을 수 있다
        }
        return t;
    }

    /** CraftScheduler.mainThreadHeartbeat: 이번 틱에 차례가 된 작업을 모두 비운다(그 사이 새로 들어온 지연 0 작업도 같은 틱에). */
    private void heartbeat() {
        if (hold.getAsBoolean()) return;   // 서버 시작 중 — 아직 첫 서버 틱 전이다
        long now = ++tick;
        try {
            management.execute(() -> runAsyncTick(now));   // 동기 대기열보다 먼저(CraftScheduler.mainThreadHeartbeat)
        } catch (RejectedExecutionException closed) {
            // 닫는 중 — 비동기 쪽은 더 돌지 않는다
        }
        List<Task> again = new ArrayList<>();
        // 한 박동의 동기 작업 전체를 한 표시 구간으로 — 작업이 빌린 region 은 이번 비움이 끝날 때 한꺼번에 돌려준다(작업마다 넘겨주고 받지 않는다)
        try (PrimaryThread.Scope ignored = PrimaryThread.enter()) {
            drain(now, again);
        }
        if (!again.isEmpty()) {
            synchronized (queue) {
                for (Task t : again) if (!t.cancelled) queue.add(t);
            }
        }
    }

    /** 관리 스레드: 이번 틱에 차례가 된 비동기 작업을 풀로 넘긴다(CraftAsyncScheduler.runTasks). 반복 작업의 다음 회차는 이번 비움이 끝난 뒤 들어간다. */
    private void runAsyncTick(long now) {
        List<Task> again = new ArrayList<>();
        try {
            while (true) {
                Task t;
                synchronized (asyncQueue) {
                    if (asyncQueue.isEmpty()) break;
                    t = asyncQueue.first();
                    if (t.nextRun > now) break;
                    asyncQueue.pollFirst();
                }
                if (t.cancelled) continue;
                t.arrive(now);
                if (t.period > 0 && !t.cancelled) {
                    t.nextRun = now + t.period;
                    again.add(t);
                }
            }
        } catch (Throwable e) {
            SERVER_LOG.error("Exception in the Craft Async Scheduler management thread", e);
        } finally {
            if (!again.isEmpty()) {
                synchronized (asyncQueue) {
                    for (Task t : again) if (!t.cancelled) asyncQueue.add(t);
                }
            }
        }
    }

    private void drain(long now, List<Task> again) {
        while (true) {
            Task t;
            synchronized (queue) {
                if (queue.isEmpty()) break;
                t = queue.first();
                if (t.nextRun > now) break;
                queue.pollFirst();
            }
            if (t.cancelled) continue;
            t.arrive(now);
            if (t.period > 0 && !t.cancelled) {
                t.nextRun = now + t.period;
                again.add(t);
            }
        }
    }

    /** 작업이 던진 오류를 로그 뒤에 넘겨받는다(Bukkit 손잡이는 이 코어가 모르므로 겉껍데기가 꽂는다). */
    @FunctionalInterface
    public interface FailureHook { void failed(LegacyTask task, String message, Throwable error); }

    private static volatile FailureHook failureHook;

    public static void failureHook(FailureHook hook) { failureHook = hook; }

    private final class Task implements LegacyTask {
        final int id;
        final FurnacePlugin plugin;
        final Runnable body;
        final boolean sync;
        volatile long period;
        final long createdAt = System.nanoTime();
        final Runnable onCancel;
        final Timing timing;
        final Set<Thread> asyncThreads = ConcurrentHashMap.newKeySet();
        /** 한 번 작업의 몸통을 "돌린다/취소한다" 중 먼저 잡은 쪽이 이긴다(취소와 도착이 엇갈려도 future 가 반드시 끝난다). */
        final AtomicBoolean claimed = new AtomicBoolean();
        volatile long nextRun;
        volatile boolean cancelled;
        /** callSyncMethod 의 future(그 밖의 작업은 null). 만들 때 정해져 바뀌지 않는다. */
        final Future<?> future;

        @Override
        public Future<?> syncCall() { return future; }

        @Override
        public long periodTicks() { return period; }

        @Override
        public void periodTicks(long period) { this.period = period; }

        @Override
        public long nextRunTick() { return nextRun; }

        @Override
        public void nextRunTick(long value) {
            TreeSet<Task> q = sync ? queue : asyncQueue;
            synchronized (q) {   // 트리는 nextRun 순이라 빼고 바꾼 뒤 다시 넣는다
                boolean queued = q.remove(this);
                nextRun = value;
                if (queued) q.add(this);
            }
        }

        @Override
        public long createdAtNanos() { return createdAt; }

        @Override
        public Runnable body() { return body; }

        private volatile Object view;

        @Override
        @SuppressWarnings("unchecked")
        public <T> T view(java.util.function.Function<LegacyTask, T> make) {
            Object v = view;
            if (v == null) {
                synchronized (this) {
                    v = view;
                    if (v == null) view = v = make.apply(this);
                }
            }
            return (T) v;
        }

        Task(int id, FurnacePlugin plugin, Runnable body, boolean sync, long period, Runnable onCancel, Future<?> future) {
            this.id = id;
            this.future = future;
            this.plugin = plugin;
            this.body = body;
            this.sync = sync;
            this.period = period;
            this.onCancel = onCancel;
            String n = body.getClass().getName();
            int cut = n.indexOf('/') < 0 ? n.length() : n.indexOf('/');
            this.timing = server.profiler().timing(plugin, sync ? PluginProfiler.Kind.TASK : PluginProfiler.Kind.ASYNC,
                    n.substring(n.lastIndexOf('.', cut) + 1));
        }

        /** 박동(전역 스레드)에서 차례가 됐다. */
        void arrive(long now) {
            if (sync) {
                execute();
                if (period <= 0) retire();
            } else {
                try {
                    asyncPool.execute(this::executeAsync);
                } catch (RejectedExecutionException e) {
                    cancel();
                }
            }
        }

        private void executeAsync() {
            Thread me = Thread.currentThread();
            // Paper: 일하는 동안 스레드 이름에 플러그인 이름을 붙인다 — 스레드 덤프에서 어느 플러그인인지 보인다
            String nameBefore = me.getName();
            try {
                me.setName(nameBefore + " - " + plugin.name());
            } catch (SecurityException ignored) {
                // 이름을 못 바꿔도 일은 한다
            }
            // 일꾼 등록·해제는 한 모니터 안에서 한다(Paper 의 synchronized(workers)): 겹치는 회차가 "비었다" 확인과 목록 제거 사이에 끼어들어
            // 도는 중인 회차가 일꾼 목록에서 빠지는 일이 없다. 이미 취소됐으면 일꾼으로 넣지 않는다(CANCEL 을 잠금 안에서 먼저 본다).
            boolean worker;
            synchronized (asyncThreads) {
                worker = !cancelled;
                if (worker) {
                    asyncThreads.add(me);
                    asyncRunning.put(id, this);
                }
            }
            try {
                execute();
            } finally {
                if (worker) {
                    synchronized (asyncThreads) {
                        asyncThreads.remove(me);
                        if (asyncThreads.isEmpty()) asyncRunning.remove(id, this);
                    }
                }
                try {
                    me.setName(nameBefore);
                } catch (SecurityException ignored) {
                    // 위와 같다
                }
                if (period <= 0) retire();
            }
        }

        private void execute() {
            if (cancelled) return;
            if (!plugin.isEnabled()) {
                cancel();
                return;
            }
            if (period <= 0 && !claimed.compareAndSet(false, true)) return;   // 그 사이 취소가 먼저 잡았다
            running.incrementAndGet();
            long t0 = timing.start();
            try (PrimaryThread.Scope ignored = sync ? PrimaryThread.enter() : null) {
                body.run();
            } catch (Throwable t) {
                String message = "Task #" + id + " for " + plugin.description().fullName() + " generated an exception";
                plugin.logger().log(Level.WARNING, message, t);
                FailureHook hook = failureHook;
                if (hook != null) hook.failed(this, message, t);
            } finally {
                timing.stop(t0);
                running.decrementAndGet();
            }
        }

        final AtomicInteger running = new AtomicInteger();

        /** 한 번 작업이 끝났다 — 목록에서 뺀다. */
        private void retire() {
            tasks.remove(id);
            book.remove(plugin, this);
        }

        /** future.cancel 용: 몸통이 아직 시작 전이면 취소하고 true(onCancel 은 부르지 않는다 — future 가 직접 끝난다). */
        boolean cancelUnclaimed() {
            if (!claimed.compareAndSet(false, true)) return false;
            cancelled = true;
            tasks.remove(id);
            book.remove(plugin, this);
            unqueue();
            return true;
        }

        /** 대기열에서 뺀다. 도는 중이라 대기열에 없으면 아무 일도 없다(다시 넣는 쪽이 같은 모니터 안에서 cancelled 를 본다). */
        private void unqueue() {
            TreeSet<Task> q = sync ? queue : asyncQueue;
            synchronized (q) {
                q.remove(this);
            }
        }

        @Override
        public void runBody() { body.run(); }

        @Override
        public int taskId() { return id; }

        @Override
        public FurnacePlugin owner() { return plugin; }

        @Override
        public boolean isSync() { return sync; }

        @Override
        public boolean isCancelled() { return cancelled; }

        @Override
        public void cancel() {
            if (cancelled) return;
            cancelled = true;
            tasks.remove(id);
            book.remove(plugin, this);
            unqueue();
            if (onCancel != null && claimed.compareAndSet(false, true)) onCancel.run();
        }
    }
}

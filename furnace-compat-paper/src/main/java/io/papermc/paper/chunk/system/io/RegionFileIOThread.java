package io.papermc.paper.chunk.system.io;

import ca.spottedleaf.concurrentutil.executor.Cancellable;
import ca.spottedleaf.concurrentutil.executor.standard.PrioritisedExecutor;
import java.util.function.BiConsumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import org.domi.furnace.compat.nms.NmsStorage;

/**
 * Paper(moonrise) 지역 파일 IO 스레드의 정적 읽기 길(NMS shim 5e — voxy 가 먼 거리 지형을 디스크에서 읽는다). Furnace 는 서버의 IO 차례(그 파일의 앞선 저장 뒤)에서
 * 읽는다 — 저장 대기분을 돌려주는 Paper 와 끝 상태가 같다. 우선순위는 받기만 한다(Furnace IO 차례는 들어온 순서). 저장도 그 차례에 넣는다.
 */
public final class RegionFileIOThread extends ca.spottedleaf.concurrentutil.executor.standard.PrioritisedQueueExecutorThread {

    /** 서버의 IO 차례를 대신 나타내는 자리 하나(처음 물을 때 만든다). 켜지 않는다 — 일은 서버 IO 차례가 한다. */
    private static final class Lane { static final RegionFileIOThread ONLY = new RegionFileIOThread(0); }

    static RegionFileIOThread selectThread(ServerLevel world, int chunkX, int chunkZ, RegionFileType type) { return Lane.ONLY; }

    /** 여기로 넣은 읽기·쓰기 수와 끝난 수. */
    private static final java.util.concurrent.atomic.AtomicLong SCHEDULED = new java.util.concurrent.atomic.AtomicLong();
    private static final java.util.concurrent.atomic.AtomicLong EXECUTED = new java.util.concurrent.atomic.AtomicLong();

    /** 아직 끝나지 않은 일(월드·청크·종류마다 마지막 것). */
    private static final java.util.concurrent.ConcurrentHashMap<Place, Pending> PENDING = new java.util.concurrent.ConcurrentHashMap<>();

    private record Place(ServerLevel world, int chunkX, int chunkZ, RegionFileType type) {}

    private static final class Pending {
        final boolean write;
        final CompoundTag data;
        volatile PrioritisedExecutor.Priority priority;

        Pending(boolean write, CompoundTag data, PrioritisedExecutor.Priority priority) {
            this.write = write;
            this.data = data;
            this.priority = priority;
        }
    }

    private RegionFileIOThread(int threadNumber) {
        super((PrioritisedExecutor) new ca.spottedleaf.concurrentutil.executor.standard.PrioritisedThreadedTaskQueue());
        setName("RegionFile I/O Thread #" + threadNumber);
    }

    /** 일을 시작했다고 적고, 끝나면 지운다. 기다리는 쓰기 위에 겹친 읽기는 그 쓰기를 가리지 않는다. */
    private static void track(Place at, Pending p, java.util.concurrent.CompletableFuture<?> work) {
        SCHEDULED.incrementAndGet();
        PENDING.compute(at, (k, old) -> old != null && old.write && !p.write ? old : p);
        work.whenComplete((r, e) -> {
            PENDING.remove(at, p);
            EXECUTED.incrementAndGet();
        });
    }

    /** Paper: 서버가 켜질 때 이미 켰으므로 다시 부르면 언제나 이 예외다. */
    public static void init(int threads) { throw new IllegalStateException("Already initialised threads"); }

    /** 서버의 저장까지 멈추는 일이라 받지 않는다. 모두 쓰일 때까지 기다리려면 {@link #flush} 를 쓴다. */
    public static void close(boolean wait) {
        throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("RegionFileIOThread#close",
                "the server owns its region file IO and closes it when it stops (use flush() to wait for pending writes)");
    }

    public static long[] getExecutedTasks() { return new long[] {EXECUTED.get()}; }

    public static long[] getTasksScheduled() { return new long[] {SCHEDULED.get()}; }

    /** 여기로 넣어 아직 안 쓰인 저장 값(없거나 지우는 것이면 null). 서버가 스스로 하는 저장은 {@link #loadData} 가 그 뒤의 값을 준다. */
    public static CompoundTag getPendingWrite(ServerLevel world, int chunkX, int chunkZ, RegionFileType type) {
        Pending p = PENDING.get(new Place(world, chunkX, chunkZ, type));
        return p == null || !p.write ? null : p.data;
    }

    CompoundTag getPendingWriteInternal(ServerLevel world, int chunkX, int chunkZ, RegionFileType type) { return getPendingWrite(world, chunkX, chunkZ, type); }

    /** 걸려 있는 일의 우선순위(없으면 Paper 처럼 COMPLETING). */
    public static PrioritisedExecutor.Priority getPriority(ServerLevel world, int chunkX, int chunkZ, RegionFileType type) {
        Pending p = PENDING.get(new Place(world, chunkX, chunkZ, type));
        return p == null ? PrioritisedExecutor.Priority.COMPLETING : p.priority;
    }

    PrioritisedExecutor.Priority getPriorityInternal(ServerLevel world, int chunkX, int chunkZ, RegionFileType type) { return getPriority(world, chunkX, chunkZ, type); }

    private static void priority(ServerLevel world, int chunkX, int chunkZ, RegionFileType type, PrioritisedExecutor.Priority to,
                                 java.util.function.BinaryOperator<PrioritisedExecutor.Priority> pick) {
        Pending p = PENDING.get(new Place(world, chunkX, chunkZ, type));
        if (p == null) return;
        if (!PrioritisedExecutor.Priority.isValidPriority(to)) throw new IllegalArgumentException("Invalid priority " + to);
        p.priority = pick.apply(p.priority, to);
    }

    /** 걸려 있는 일의 우선순위를 바꾼다. 서버 IO 차례는 들어온 순서라 {@link #getPriority} 로 보이는 값만 바뀐다. */
    public static void setPriority(ServerLevel world, int chunkX, int chunkZ, RegionFileType type, PrioritisedExecutor.Priority priority) {
        priority(world, chunkX, chunkZ, type, priority, (now, to) -> to);
    }

    public static void raisePriority(ServerLevel world, int chunkX, int chunkZ, RegionFileType type, PrioritisedExecutor.Priority priority) {
        priority(world, chunkX, chunkZ, type, priority, PrioritisedExecutor.Priority::max);
    }

    public static void lowerPriority(ServerLevel world, int chunkX, int chunkZ, RegionFileType type, PrioritisedExecutor.Priority priority) {
        priority(world, chunkX, chunkZ, type, priority, PrioritisedExecutor.Priority::min);
    }

    void setPriorityInternal(ServerLevel world, int chunkX, int chunkZ, RegionFileType type, PrioritisedExecutor.Priority priority) {
        setPriority(world, chunkX, chunkZ, type, priority);
    }

    void raisePriorityInternal(ServerLevel world, int chunkX, int chunkZ, RegionFileType type, PrioritisedExecutor.Priority priority) {
        raisePriority(world, chunkX, chunkZ, type, priority);
    }

    void lowerPriorityInternal(ServerLevel world, int chunkX, int chunkZ, RegionFileType type, PrioritisedExecutor.Priority priority) {
        lowerPriority(world, chunkX, chunkZ, type, priority);
    }

    void scheduleSaveInternal(ServerLevel world, int chunkX, int chunkZ, CompoundTag data, RegionFileType type, PrioritisedExecutor.Priority priority) {
        scheduleSave(world, chunkX, chunkZ, data, type, priority);
    }

    Cancellable loadDataAsyncInternal(ServerLevel world, int chunkX, int chunkZ, RegionFileType type, BiConsumer<CompoundTag, Throwable> onComplete, boolean intendingToBlock,
                                      PrioritisedExecutor.Priority priority) {
        return loadDataAsync(world, chunkX, chunkZ, type, onComplete, intendingToBlock, priority);
    }

    /** Paper 와 같은 차례: region/·poi/·entities/. */
    public enum RegionFileType {
        CHUNK_DATA, POI_DATA, ENTITY_DATA
    }

    static final RegionFileType[] CACHED_REGIONFILE_TYPES = RegionFileType.values();

    /** 지금 스레드가 지역 파일 IO 스레드인가. Furnace 는 읽은 결과·콜백을 서버 비동기 일꾼에서 내고 IO 차례에서 플러그인 코드를 돌리지 않으므로 늘 거짓. */
    public static boolean isRegionFileThread() { return false; }

    /**
     * 디스크에서 그 청크의 데이터를 읽어 콜백(데이터 또는 null, 오류 또는 null)에 넘긴다. 아무 스레드. Paper 는 콜백을 IO 스레드에서 부르지만 Furnace 의 IO 차례는
     * 저장도 맡으므로 서버 비동기 일꾼에서 부른다(콜백 안에서 {@link #loadData} 로 이어 읽어도 막히지 않는다).
     */
    public static Cancellable loadDataAsync(ServerLevel world, int chunkX, int chunkZ, RegionFileType type, BiConsumer<CompoundTag, Throwable> onComplete,
                                           boolean intendingToBlock) {
        return loadDataAsync(world, chunkX, chunkZ, type, onComplete, intendingToBlock, PrioritisedExecutor.Priority.NORMAL);
    }

    /** {@link #loadDataAsync(ServerLevel, int, int, RegionFileType, BiConsumer, boolean)} 와 같다(우선순위는 받기만 한다). */
    public static Cancellable loadDataAsync(ServerLevel world, int chunkX, int chunkZ, RegionFileType type, BiConsumer<CompoundTag, Throwable> onComplete,
                                           boolean intendingToBlock, PrioritisedExecutor.Priority priority) {
        if (!PrioritisedExecutor.Priority.isValidPriority(priority)) throw new IllegalArgumentException("Invalid priority: " + priority);
        CancellableRead handle = new CancellableRead(onComplete);
        var read = NmsStorage.read(world, type.ordinal(), chunkX, chunkZ, "RegionFileIOThread#loadDataAsync");
        track(new Place(world, chunkX, chunkZ, type), new Pending(false, null, priority), read);
        read.whenComplete((tag, err) -> {
            var callback = handle.take();
            if (callback != null) callback.accept(err == null ? tag : null, err == null ? null : NmsStorage.unwrap(err));
        });
        return handle;
    }

    /** 걸어 둔 읽기 하나. Paper {@code loadChunkData} 가 이 클래스의 배열에 담는다. */
    static final class CancellableRead implements Cancellable {

        private BiConsumer<CompoundTag, Throwable> callback;

        CancellableRead(BiConsumer<CompoundTag, Throwable> callback) { this.callback = callback; }

        /** 콜백을 한 번만 꺼낸다(이미 부르거나 취소했으면 null). */
        synchronized BiConsumer<CompoundTag, Throwable> take() {
            BiConsumer<CompoundTag, Throwable> now = callback;
            callback = null;
            return now;
        }

        /** 콜백이 아직 안 불렸으면 부르지 않게 하고 참. */
        @Override
        public boolean cancel() { return take() != null; }
    }

    /**
     * 디스크에서 그 청크의 데이터를 읽어 돌려준다(없으면 null). 읽을 때까지 기다린다 — Paper 처럼 어느 스레드에서나 막고 기다리며, 구역 스레드에서 부르면 그 구역 틱이
     * 디스크 읽기만큼 늦는다.
     */
    public static CompoundTag loadData(ServerLevel world, int chunkX, int chunkZ, RegionFileType type, PrioritisedExecutor.Priority priority)
            throws java.io.IOException {
        try {
            return NmsStorage.read(world, type.ordinal(), chunkX, chunkZ, "RegionFileIOThread#loadData").join();
        } catch (java.util.concurrent.CompletionException e) {
            Throwable t = NmsStorage.unwrap(e);
            if (t instanceof java.io.IOException io) throw io;
            if (t instanceof RuntimeException re) throw re;
            if (t instanceof Error er) throw er;
            throw new java.io.IOException(t);
        }
    }

    /** Paper: 이 스레드가 IO 를 기다릴 때의 우선순위 — 틱 스레드면 BLOCKING, 아니면 HIGHEST. */
    public static PrioritisedExecutor.Priority getIOBlockingPriorityForCurrentThread() {
        return io.papermc.paper.util.TickThread.isTickThread() ? PrioritisedExecutor.Priority.BLOCKING : PrioritisedExecutor.Priority.HIGHEST;
    }

    /** 그 청크의 저장된 데이터를 바꾼다(data 가 null 이면 지운다). 기다리지 않으며, 뒤에 부른 읽기는 이 값을 본다. 쓰기 실패는 Paper 처럼 로그로 남긴다. 아무 스레드. */
    public static void scheduleSave(ServerLevel world, int chunkX, int chunkZ, CompoundTag data, RegionFileType type) {
        scheduleSave(world, chunkX, chunkZ, data, type, PrioritisedExecutor.Priority.NORMAL);
    }

    /** {@link #scheduleSave(ServerLevel, int, int, CompoundTag, RegionFileType)} 와 같다(우선순위는 받기만 한다). */
    public static void scheduleSave(ServerLevel world, int chunkX, int chunkZ, CompoundTag data, RegionFileType type, PrioritisedExecutor.Priority priority) {
        if (!PrioritisedExecutor.Priority.isValidPriority(priority)) throw new IllegalArgumentException("Invalid priority: " + priority);
        var write = NmsStorage.write(world, type.ordinal(), chunkX, chunkZ, data, "RegionFileIOThread#scheduleSave");
        track(new Place(world, chunkX, chunkZ, type), new Pending(true, data, priority), write);
        write.whenComplete((ok, err) -> {
            if (err == null) return;
            org.slf4j.LoggerFactory.getLogger(RegionFileIOThread.class).error(org.domi.furnace.compat.i18n.CompatLang.t("compat.region-write-failed",
                    type, chunkX, chunkZ, world.getWorld().getName()), NmsStorage.unwrap(err));
        });
    }

    /** 지금까지 넣은 읽기·저장이 모두 끝날 때까지 기다린다(모든 월드). */
    public static void flush() {
        try {
            NmsStorage.barrier();
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** 그 월드의 지역 파일들을 디스크에 내린다. */
    public static void flushRegionStorages(ServerLevel world) throws java.io.IOException { org.domi.furnace.compat.nms.NmsLevelStorages.flush(world); }
}

package io.papermc.paper.chunk.system.scheduling;

import ca.spottedleaf.concurrentutil.executor.standard.PrioritisedExecutor;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.ChunkStatus;
import org.domi.furnace.compat.nms.NmsChunkLoads;

/**
 * Paper(Moonrise) 청크 작업 스케줄러의 레벨마다 하나인 보기(2026-12-22, 설계 docs/compat/chunk-holders-2026-12-22.md). Furnace 의 청크 불러오기·생성·빛은 서버가 제 차례로
 * 하므로 여기에는 Paper 의 작업 줄·잠금이 없고, 불러오기 요청은 {@link NmsChunkLoads} 가 서버로 옮긴다. 우선순위는 값만 검사한다(ChunkSystem 과 같다).
 */
public final class ChunkTaskScheduler {

    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(ChunkTaskScheduler.class);

    private static final AtomicLong CHUNK_LOAD_IDS = new AtomicLong();
    private static final AtomicLong NON_FULL_CHUNK_LOAD_IDS = new AtomicLong();
    private static final AtomicLong ENTITY_LOAD_IDS = new AtomicLong();
    private static final AtomicLong POI_LOAD_IDS = new AtomicLong();
    private static final AtomicLong CHUNK_RELIGHT_IDS = new AtomicLong();

    /** 단계마다, 그 단계까지 만들 때 건드릴 수 있는 둘레 칸 수(Paper 와 같은 계산). */
    private static final int[] ACCESS_RADIUS_TABLE = new int[ChunkStatus.getStatusList().size()];
    private static final int maxAccessRadius;

    static {
        int max = 0;
        for (ChunkStatus s : ChunkStatus.getStatusList()) max = Math.max(max, ACCESS_RADIUS_TABLE[s.getIndex()] = getAccessRadius0(s));
        maxAccessRadius = max;
    }

    /** 지금 청크를 기다리는 곳의 기록(플러그인이 적은 것 — 서버는 기다리는 스레드를 따로 감시한다). */
    private static final java.util.ArrayDeque<ChunkInfo> WAITING_CHUNKS = new java.util.ArrayDeque<>();

    public final ServerLevel world;
    public final ChunkHolderManager chunkHolderManager;

    private ChunkTaskScheduler(ServerLevel world) {
        this.world = world;
        this.chunkHolderManager = new ChunkHolderManager(world, this);
        this.tasks = new org.domi.furnace.compat.nms.NmsChunkTasks(world);
    }

    private final org.domi.furnace.compat.nms.NmsChunkTasks tasks;

    /** 기다리는 청크 하나. */
    public static final class ChunkInfo {

        public final int chunkX;
        public final int chunkZ;
        public final ServerLevel world;

        public ChunkInfo(int chunkX, int chunkZ, ServerLevel world) {
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
            this.world = world;
        }

        @Override
        public String toString() { return "[( " + chunkX + "," + chunkZ + ") in '" + world.getWorld().getName() + "']"; }
    }

    private static int getAccessRadius0(ChunkStatus genStatus) {
        if (genStatus == ChunkStatus.EMPTY) return 0;
        int radius = Math.max(genStatus.loadRange, genStatus.getRange());
        int max = radius;
        for (int i = 1; i <= radius; i++) {
            ChunkStatus need = net.minecraft.server.level.ChunkLevel.generationStatus(net.minecraft.server.level.ChunkLevel.byStatus(genStatus) + i);
            max = Math.max(max, i + ACCESS_RADIUS_TABLE[need.getIndex()]);
        }
        return max;
    }

    /** Paper: 이미 준비돼 있으면 아무 일도 하지 않는다(켜진 서버에서는 늘 그렇다). */
    public static void init(io.papermc.paper.configuration.GlobalConfiguration.ChunkSystem config) {}

    public static int getMaxAccessRadius() { return maxAccessRadius; }

    public static int getAccessRadius(ChunkStatus genStatus) { return ACCESS_RADIUS_TABLE[genStatus.getIndex()]; }

    public static int getAccessRadius(FullChunkStatus status) { return status.ordinal() - 1 + getAccessRadius(ChunkStatus.FULL); }

    public static void pushChunkWait(ServerLevel world, int chunkX, int chunkZ) {
        synchronized (WAITING_CHUNKS) { WAITING_CHUNKS.push(new ChunkInfo(chunkX, chunkZ, world)); }
    }

    public static void popChunkWait() {
        synchronized (WAITING_CHUNKS) { WAITING_CHUNKS.pop(); }
    }

    public static ChunkInfo[] getChunkInfos() {
        synchronized (WAITING_CHUNKS) { return WAITING_CHUNKS.toArray(new ChunkInfo[0]); }
    }

    /**
     * Paper: FULL 이 아닌 단계를 기다리기 전에 불러오기를 시작시킨다. 그 청크를 쥔 티켓이 그 단계에 못 미치면 거짓. 서버는 티켓이 걸린 청크를 스스로 올리므로
     * 티켓이 있으면 이미 시작된 것이다.
     */
    public boolean beginChunkLoadForNonFullSync(int chunkX, int chunkZ, ChunkStatus toStatus, PrioritisedExecutor.Priority priority) {
        check(priority);
        int minLevel = net.minecraft.server.level.ChunkLevel.byStatus(toStatus);
        if (chunkHolderManager.getChunkHolder(chunkX, chunkZ) != null) return true;
        var tickets = chunkHolderManager.getTicketsCopy().get(net.minecraft.world.level.ChunkPos.asLong(chunkX, chunkZ));
        return tickets != null && !tickets.isEmpty() && tickets.first().getTicketLevel() <= minLevel;
    }

    /** 자리가 없는 일을 주 스레드(전역 스레드)에서 돌린다. */
    public PrioritisedExecutor.PrioritisedTask scheduleChunkTask(Runnable run) { return scheduleChunkTask(run, PrioritisedExecutor.Priority.NORMAL); }

    public PrioritisedExecutor.PrioritisedTask scheduleChunkTask(Runnable run, PrioritisedExecutor.Priority priority) { return tasks.queue(run, priority); }

    /** 그 청크의 주인 스레드에서 돌린다(Paper 는 주 스레드). */
    public PrioritisedExecutor.PrioritisedTask scheduleChunkTask(int chunkX, int chunkZ, Runnable run) {
        return scheduleChunkTask(chunkX, chunkZ, run, PrioritisedExecutor.Priority.NORMAL);
    }

    public PrioritisedExecutor.PrioritisedTask scheduleChunkTask(int chunkX, int chunkZ, Runnable run, PrioritisedExecutor.Priority priority) {
        return tasks.queue(chunkX, chunkZ, run, priority);
    }

    /** 위와 같되 만들기만 한다({@code queue()} 를 불러야 돈다). */
    public PrioritisedExecutor.PrioritisedTask createChunkTask(int chunkX, int chunkZ, Runnable run) {
        return createChunkTask(chunkX, chunkZ, run, PrioritisedExecutor.Priority.NORMAL);
    }

    public PrioritisedExecutor.PrioritisedTask createChunkTask(int chunkX, int chunkZ, Runnable run, PrioritisedExecutor.Priority priority) {
        return tasks.create(chunkX, chunkZ, run, priority);
    }

    public void executeTasksUntil(java.util.function.BooleanSupplier exit) { tasks.runUntil(exit); }

    /** 호환 모듈 전용 — {@link ServerLevel} 이 하나 만들어 쥔다. */
    public static ChunkTaskScheduler furnaceFor(ServerLevel world) { return new ChunkTaskScheduler(world); }

    private static void check(PrioritisedExecutor.Priority priority) {
        if (!PrioritisedExecutor.Priority.isValidPriority(priority)) throw new IllegalArgumentException("Invalid priority " + priority);
    }

    /** 플러그인이 넣은 청크 일({@link #scheduleChunkTask}) 가운데 지금 스레드가 맡은 것 하나를 돌린다. 없으면 거짓. */
    public boolean executeMainThreadTask() { return tasks.runOne(); }

    public void raisePriority(int x, int z, PrioritisedExecutor.Priority priority) { check(priority); }

    public void setPriority(int x, int z, PrioritisedExecutor.Priority priority) { check(priority); }

    public void lowerPriority(int x, int z, PrioritisedExecutor.Priority priority) { check(priority); }

    public void scheduleTickingState(int chunkX, int chunkZ, FullChunkStatus toStatus, boolean addTicket, PrioritisedExecutor.Priority priority, Consumer<LevelChunk> onComplete) {
        check(priority);
        NmsChunkLoads.scheduleTicking(world, chunkX, chunkZ, toStatus, addTicket, onComplete);
    }

    public void scheduleChunkLoad(int chunkX, int chunkZ, boolean gen, ChunkStatus toStatus, boolean addTicket, PrioritisedExecutor.Priority priority, Consumer<ChunkAccess> onComplete) {
        check(priority);
        NmsChunkLoads.schedule(world, chunkX, chunkZ, gen, toStatus, addTicket, onComplete);
    }

    public void scheduleChunkLoad(int chunkX, int chunkZ, ChunkStatus toStatus, boolean addTicket, PrioritisedExecutor.Priority priority, Consumer<ChunkAccess> onComplete) {
        scheduleChunkLoad(chunkX, chunkZ, true, toStatus, addTicket, priority, onComplete);
    }

    @Override
    public String toString() { return "ChunkTaskScheduler[" + world.getWorld().getName() + "]"; }
}

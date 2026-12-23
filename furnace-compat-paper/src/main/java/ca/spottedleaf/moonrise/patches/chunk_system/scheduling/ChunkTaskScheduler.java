package ca.spottedleaf.moonrise.patches.chunk_system.scheduling;

import ca.spottedleaf.concurrentutil.executor.standard.PrioritisedExecutor;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.domi.furnace.compat.nms.NmsChunkLoads;

/**
 * Paper(Moonrise) 청크 작업 스케줄러의 레벨마다 하나인 보기(2026-12-22, 설계 docs/compat/chunk-holders-2026-12-22.md). Furnace 의 청크 불러오기·생성·빛은 서버가 제 차례로
 * 하므로 여기에는 Paper 의 작업 줄·잠금이 없고, 불러오기 요청은 {@link NmsChunkLoads} 가 서버로 옮긴다. 우선순위는 값만 검사한다(ChunkSystem 과 같다).
 */
public final class ChunkTaskScheduler {

    public static final TicketType<Long> CHUNK_LOAD = TicketType.create("chunk_system:chunk_load", Long::compareTo);
    private static final AtomicLong CHUNK_LOAD_IDS = new AtomicLong();
    public static final TicketType<Long> NON_FULL_CHUNK_LOAD = TicketType.create("chunk_system:non_full_load", Long::compareTo);
    private static final AtomicLong NON_FULL_CHUNK_LOAD_IDS = new AtomicLong();
    public static final TicketType<Long> ENTITY_LOAD = TicketType.create("chunk_system:entity_load", Long::compareTo);
    private static final AtomicLong ENTITY_LOAD_IDS = new AtomicLong();
    public static final TicketType<Long> POI_LOAD = TicketType.create("chunk_system:poi_load", Long::compareTo);
    private static final AtomicLong POI_LOAD_IDS = new AtomicLong();
    public static final TicketType<Long> CHUNK_RELIGHT = TicketType.create("starlight:chunk_relight", Long::compareTo);
    private static final AtomicLong CHUNK_RELIGHT_IDS = new AtomicLong();

    public final ServerLevel world;
    public final ChunkHolderManager chunkHolderManager;

    private ChunkTaskScheduler(ServerLevel world) {
        this.world = world;
        this.chunkHolderManager = new ChunkHolderManager(world, this);
    }

    /** 호환 모듈 전용 — {@link ServerLevel} 이 하나 만들어 쥔다. */
    public static ChunkTaskScheduler furnaceFor(ServerLevel world) { return new ChunkTaskScheduler(world); }

    public static Long getNextChunkLoadId() { return CHUNK_LOAD_IDS.getAndIncrement(); }

    public static Long getNextNonFullLoadId() { return NON_FULL_CHUNK_LOAD_IDS.getAndIncrement(); }

    public static Long getNextEntityLoadId() { return ENTITY_LOAD_IDS.getAndIncrement(); }

    public static Long getNextPoiLoadId() { return POI_LOAD_IDS.getAndIncrement(); }

    public static Long getNextChunkRelightId() { return CHUNK_RELIGHT_IDS.getAndIncrement(); }

    /** Paper: 그 단계까지 불러오는 티켓의 수준. */
    public static int getTicketLevel(ChunkStatus status) { return ChunkLevel.byStatus(status); }

    private static void check(PrioritisedExecutor.Priority priority) {
        if (!PrioritisedExecutor.Priority.isValidPriority(priority)) throw new IllegalArgumentException("Invalid priority " + priority);
    }

    /** 서버의 청크 작업은 그 청크의 주인 스레드가 돌린다 — 주 스레드가 대신 돌려 줄 것이 없어 늘 거짓이다. */
    public boolean executeMainThreadTask() { return false; }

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

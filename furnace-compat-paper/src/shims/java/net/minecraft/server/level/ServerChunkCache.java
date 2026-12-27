package net.minecraft.server.level;

import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkSource;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.ChunkStatus;
import org.domi.furnace.compat.nms.NmsChunks;

/**
 * 서버 청크 공급원 shim(Mojang 이름, N2a): {@code ServerLevel#getChunkSource()}. 돌려주는 청크는 서버 청크의 보기({@link LevelChunk})이고,
 * 로드 여부는 아무 스레드에서나 본다. 주인 region 이 아닌 스레드에서는 주인이 틱 끝에 낸 공개 스냅샷을 읽는다(N2b-3).
 * Paper 와 다른 점: 로드돼 있지 않은 청크를 동기로 불러오지 않는다 — create=true 로 그런 청크를 달라고 하면 IllegalStateException.
 * 생성 단계가 FULL 아닌 청크(생성 중)는 보이지 않는다. 청크 지도(자리 찾기·받는 플레이어)·티켓·빛 다시 계산 부탁은 N2b-6, 엔티티 추적기는 N3a.
 *
 * <p>플러그인은 자기가 만든 임시 레벨({@link ServerLevel} 의 Paper 생성자)에만 자기 청크 공급원을 만들어 붙일 수 있다(2026-12-27 — 바닐라 생성 단계를 플러그인이
 * 스스로 돌리는 땅 다시 만들기 꼴). 그 객체는 받은 생성기로 구조물 배치·난수 상태를 만들고, 청크·저장·틱은 서버 월드와 이어지지 않는다.
 */
@org.domi.furnace.compat.nms.NmsInheritable
class ServerChunkCache {

    private final ServerLevel level;
    /** 청크 지도(N2b-6) — 청크 자리 찾기와 그 청크를 받는 플레이어. */
    public final ChunkMap chunkMap;
    /** 바닐라 주 스레드 실행기 — Furnace 는 전역 스레드에서 돈다(N2b-6). */
    public final MainThreadExecutor mainThreadProcessor;
    private final ThreadedLevelLightEngine lightEngine;
    /** 바닐라: 청크 지도의 거리(티켓) 관리자. */
    private final DistanceManager distanceManager;

    /** 호환 모듈 전용(ServerLevel 이 만든다). */
    ServerChunkCache(ServerLevel level) {
        this.level = level;
        this.mainThreadProcessor = new MainThreadExecutor(level);
        this.lightEngine = new ThreadedLevelLightEngine(level);
        this.chunkMap = new ChunkMap(level, lightEngine);
        this.distanceManager = chunkMap.getDistanceManager();
    }

    /**
     * 바닐라 생성자: 플러그인이 만든 임시 레벨의 청크 공급원. 받은 생성기가 이 공급원의 생성기다. 저장 손잡이·실행기·거리·진행 알림은 쓰지 않는다 — 임시 레벨은
     * 저장하지 않고 틱을 돌지 않는다.
     *
     * @throws org.domi.furnace.compat.nms.UnsupportedNmsCall 서버 월드를 줄 때. 서버 월드의 청크는 서버만 다룬다(둘이 다루면 저장과 틱이 섞인다)
     */
    public ServerChunkCache(ServerLevel level, net.minecraft.world.level.storage.LevelStorageSource.LevelStorageAccess session, com.mojang.datafixers.DataFixer dataFixer,
            net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager templates, java.util.concurrent.Executor workerExecutor,
            net.minecraft.world.level.chunk.ChunkGenerator generator, int viewDistance, int simulationDistance, boolean dsync,
            net.minecraft.server.level.progress.ChunkProgressListener progress, net.minecraft.world.level.entity.ChunkStatusUpdateListener statusListener,
            java.util.function.Supplier<net.minecraft.world.level.storage.DimensionDataStorage> overworldDataStorage) {
        if (!level.furnaceScratch()) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("ServerChunkCache#<init>",
                    "a second chunk source on a server world would mix with its saving and ticking - only a separate level made by the plugin can have one");
        }
        this.level = level;
        this.mainThreadProcessor = new MainThreadExecutor(level);
        this.lightEngine = new ThreadedLevelLightEngine(level);
        this.chunkMap = new ChunkMap(level, lightEngine, java.util.Objects.requireNonNull(generator, "generator"));
        this.distanceManager = chunkMap.getDistanceManager();
        this.randomState = org.domi.furnace.compat.nms.NmsRandomStates.of(generator, level);
    }

    private volatile org.domi.furnace.compat.nms.NmsSpawning.Counted furnaceSpawns;
    private final java.util.concurrent.locks.ReentrantLock furnaceCounting = new java.util.concurrent.locks.ReentrantLock();

    /**
     * 바닐라: 마지막 틱의 자연 스폰 셈(종류마다의 몹 수, 스폰할 수 있는 청크 수). 서버는 region 마다 따로 세므로 틱마다 처음 물을 때 이 월드 전체를 센다.
     * 다른 스레드가 세는 중이면 앞서 센 것을 준다(처음이면 null — 바닐라도 첫 틱 전에는 null).
     */
    public net.minecraft.world.level.NaturalSpawner.SpawnState getLastSpawnState() {
        int tick = net.minecraft.server.MinecraftServer.currentTick;
        var last = furnaceSpawns;
        if ((last == null || last.tick() != tick) && !furnaceCounting.isHeldByCurrentThread()) {
            org.domi.furnace.compat.nms.NmsLevels.bridge().claimWorld(level.getWorld().furnaceHandle());   // 잠그기 전에 — 잠근 채 region 을 기다리지 않는다
            if (furnaceCounting.tryLock()) {
                try {
                    furnaceSpawns = last = org.domi.furnace.compat.nms.NmsSpawning.count(level, tick);
                } finally {
                    furnaceCounting.unlock();
                }
            }
        }
        return last == null ? null : last.state();
    }

    /** 바닐라 ServerChunkCache.MainThreadExecutor 자리: 맡긴 일을 Furnace 전역 스레드에서 돌린다. */
    public static final class MainThreadExecutor extends net.minecraft.util.thread.BlockableEventLoop<Runnable> {
        private final ServerLevel level;

        private MainThreadExecutor(ServerLevel level) {
            super("Chunk source main thread executor for " + level.getWorld().getName());
            this.level = level;
        }

        /**
         * 바닐라: 조건이 참이 될 때까지 이 실행기의 일을 돌리며 기다린다. 임시 레벨이면 전역 스레드에서도 기다린다 — 그 레벨의 청크는 region·생성 스레드가 만들고
         * 플러그인 이벤트가 없으며, 끝을 알리는 일은 이 실행기에 들어와 여기서 돈다. 서버 월드를 틱 스레드에서 기다리는 것은 전처럼 거절한다.
         */
        @Override
        public void managedBlock(java.util.function.BooleanSupplier condition) {
            if (!level.furnaceScratch() || !org.domi.furnace.compat.thread.PrimaryThread.isGlobalThread(org.domi.furnace.api.Furnace.server())) {
                super.managedBlock(condition);
                return;
            }
            var bridge = org.domi.furnace.compat.nms.NmsChunks.bridge();
            var world = level.getWorld().furnaceHandle();
            while (!condition.getAsBoolean()) {
                if (pollTask() | bridge.runScratchTasks(world)) continue;
                java.util.concurrent.locks.LockSupport.parkNanos(100_000L);
                if (Thread.interrupted()) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }

    /** 바닐라: 주 스레드 실행기에 맡기고 아직 안 돈 일의 수. */
    public int getPendingTasksCount() { return mainThreadProcessor.getPendingTasksCount(); }

    /** 바닐라의 "마지막에 물은 청크 네 개". Furnace 는 청크를 물을 때 이 표를 읽지 않으므로 {@code storeInCache}·{@code clearCache} 만 쓰는 이 객체의 표다. */
    private final long[] lastChunkPos = new long[4];
    private final ChunkStatus[] lastChunkStatus = new ChunkStatus[4];
    private final ChunkAccess[] lastChunk = new ChunkAccess[4];

    /** Paper: 그 청크를 불러와 기다린다. 다른 region 의 청크면 기다리지 않고 예외({@link #getChunk}). */
    private ChunkAccess syncLoad(int chunkX, int chunkZ, ChunkStatus toStatus) {
        ChunkAccess c = getChunk(chunkX, chunkZ, toStatus, true);
        if (c == null) throw new IllegalStateException("Chunk not loaded when requested");
        return c;
    }

    /** 바닐라: 이 청크 공급원의 월드. */
    @Override
    public net.minecraft.world.level.Level getLevel() { return level; }

    /** 바닐라: 빛 계산에 쓸 청크 — 지금 있는 청크만(불러오지 않는다), 없으면 null. */
    @Override
    public net.minecraft.world.level.chunk.LightChunk getChunkForLighting(int chunkX, int chunkZ) { return getChunkNow(chunkX, chunkZ); }

    /** 바닐라: 그 구역의 빛이 바뀌었음을 청크 자리에 알린다(보는 사람에게 다시 보낸다). 아무 스레드. */
    public void onLightUpdate(net.minecraft.world.level.LightLayer type, net.minecraft.core.SectionPos pos) {
        ChunkHolder holder = chunkMap.getVisibleChunkIfPresent(pos.chunk().toLong());
        if (holder != null) holder.sectionLightChanged(type, pos.y());
    }

    /**
     * 바닐라(주 스레드 전용) 청크 미래 — Furnace: 로드돼 있으면 끝난 미래, 아니면 그 청크를 가진 region 이 불러온 뒤(create 면 만들어서) 끝난다.
     * 못 얻으면 {@link ChunkHolder#UNLOADED_CHUNK}. Paper 의 이 메서드를 리플렉션으로 찾는 어댑터가 쓴다.
     */
    private java.util.concurrent.CompletableFuture<com.mojang.datafixers.util.Either<ChunkAccess, ChunkHolder.ChunkLoadingFailure>> getChunkFutureMainThread(int x, int z, ChunkStatus status, boolean create) {
        ChunkAccess now = getChunk(x, z, status, false);
        if (now != null) return java.util.concurrent.CompletableFuture.completedFuture(com.mojang.datafixers.util.Either.left(now));
        if (create && status != ChunkStatus.FULL) {   // 바닐라: 그 단계까지만 — EMPTY 는 디스크에서 읽기만 하고 만들지 않는다
            return org.domi.furnace.compat.nms.NmsChunkLoads.load(level, x, z, status, true)
                    .thenApply(c -> c != null ? com.mojang.datafixers.util.Either.left(c) : ChunkHolder.UNLOADED_CHUNK);
        }
        return level.getWorld().furnaceHandle().loadChunkAsync(x, z, create).thenApply(ok -> {
            ChunkAccess c = ok ? getChunkNow(x, z) : null;
            return c != null ? com.mojang.datafixers.util.Either.left(c) : ChunkHolder.UNLOADED_CHUNK;
        });
    }

    /**
     * 바닐라: 그 청크(status 까지)의 미래. Furnace 는 아무 스레드에서나 {@link #getChunkFutureMainThread} 와 같다 — 로드돼 있으면 끝난 미래, 아니면 그 청크를
     * 가진 region 이 불러온 뒤 끝난다. 바닐라 주 스레드는 끝날 때까지 기다린 뒤 돌려주지만 region 스레드가 자기 일을 기다리면 멈추므로 기다리지 않는다.
     */
    public java.util.concurrent.CompletableFuture<com.mojang.datafixers.util.Either<ChunkAccess, ChunkHolder.ChunkLoadingFailure>> getChunkFuture(int x, int z, ChunkStatus status, boolean create) {
        return getChunkFutureMainThread(x, z, status, create);
    }

    /** 바닐라: 그 청크가 다 불러져(FULL) 있는가. */
    public boolean isChunkLoaded(int x, int z) { return hasChunk(x, z); }

    /** 바닐라: {@link ChunkMap#move} — 플레이어 위치는 서버가 틱마다 스스로 반영한다. */
    public void move(ServerPlayer player) { chunkMap.move(player); }

    /** 바닐라: 그 엔티티를 추적 표에 넣는다({@link ChunkMap#addEntity}). */
    public void addEntity(net.minecraft.world.entity.Entity entity) { chunkMap.addEntity(entity); }

    /** 바닐라: 그 엔티티를 추적 표에서 뺀다({@link ChunkMap#removeEntity}). */
    public void removeEntity(net.minecraft.world.entity.Entity entity) { chunkMap.removeEntity(entity); }

    /** 바닐라: {@link ChunkMap#getTickingGenerated}. */
    public int getTickingGenerated() { return chunkMap.getTickingGenerated(); }

    /** 바닐라: 몬스터·동물 자연 스폰을 켜고 끈다(Bukkit {@code World#setSpawnFlags} 와 같은 값). */
    public void setSpawnSettings(boolean spawnMonsters, boolean spawnAnimals) { level.getWorld().setSpawnFlags(spawnMonsters, spawnAnimals); }

    /** 서버 빛 엔진({@link ThreadedLevelLightEngine} — 빛 다시 계산(T-197), 층 듣기·checkBlock(T-205)). */
    @Override
    public ThreadedLevelLightEngine getLightEngine() { return lightEngine; }

    /** 바닐라 addRegionTicket: 반경 r 티켓 = 수준 33−r. Furnace 청크 티켓으로 옮긴다({@code NmsTickets}). 아무 스레드. */
    public <T> void addRegionTicket(TicketType<T> type, ChunkPos pos, int radius, T value) {
        org.domi.furnace.compat.nms.NmsTickets.add(level, type, pos, 33 - radius, value);
    }

    public <T> void removeRegionTicket(TicketType<T> type, ChunkPos pos, int radius, T value) {
        org.domi.furnace.compat.nms.NmsTickets.remove(level, type, pos, 33 - radius, value);
    }

    /** 바닐라 addTicketAtLevel(수준을 바로 준다). */
    public <T> void addTicketAtLevel(TicketType<T> type, ChunkPos pos, int ticketLevel, T value) {
        org.domi.furnace.compat.nms.NmsTickets.add(level, type, pos, ticketLevel, value);
    }

    public <T> void removeTicketAtLevel(TicketType<T> type, ChunkPos pos, int ticketLevel, T value) {
        org.domi.furnace.compat.nms.NmsTickets.remove(level, type, pos, ticketLevel, value);
    }

    /**
     * 바닐라는 주 스레드가 아니면 주 스레드에 맡기고 기다린다 — 여기서는 로드된 청크에 공개본이 아직 없을 때만 주인 region 을 기다린다(region 이 아닌
     * 스레드, 상한 30초). 옛 주 스레드 코드(전역 빌림 구간)는 주인 region 을 빌려 읽고, create=true 면 안 올라온 청크를 Paper 처럼 그 자리에서 올린다.
     * 다른 region 의 스레드와 구간 밖 전역 스레드는 기다리지 않는다(교착) — create=true 면 IllegalStateException, false 면 null.
     */
    @Override
    public ChunkAccess getChunk(int x, int z, ChunkStatus status, boolean create) {
        LevelChunk c;
        try {
            c = NmsChunks.awaitLoadedChunk(level, x, z);   // 이번 로드 동안 같은 객체
            if (c == null && create && NmsChunks.bridge().loadChunkForPrimary(level.getWorld().furnaceHandle(), x, z)) c = NmsChunks.awaitLoadedChunk(level, x, z);
        } catch (IllegalStateException e) {
            if (create) throw e;
            return null;
        }
        if (c != null) return c;
        if (create) throw NmsChunks.notLoaded(level.getWorld().furnaceHandle(), x, z, "ServerChunkCache#getChunk");
        return null;
    }

    /** 기다리지 않는다(아무 스레드) — 주인이 아닌 스레드에서 공개본이 아직 없으면 null(주인에게 부탁해 두어 다음 틱부터 보인다). */
    @Override
    public LevelChunk getChunkNow(int x, int z) { return NmsChunks.loadedChunk(level, x, z); }

    /** Paper: 로드된 다 만든 청크면 그 청크, 아니면 null. 아무 스레드. */
    public LevelChunk getChunkAtIfLoadedImmediately(int x, int z) { return getChunkNow(x, z); }

    /** Paper: 메모리에 있는 다 만든 청크면 그 청크, 아니면 null(Furnace 는 로드된 청크와 같다). */
    public LevelChunk getChunkAtIfCachedImmediately(int x, int z) { return getChunkNow(x, z); }

    /** Paper(주 스레드용): 로드된 청크, 아니면 null. Furnace 는 아무 스레드에서나 {@link #getChunkNow} 와 같다. */
    public final LevelChunk getChunkAtIfLoadedMainThread(int x, int z) { return getChunkNow(x, z); }

    public final LevelChunk getChunkAtIfLoadedMainThreadNoCache(int x, int z) { return getChunkNow(x, z); }

    /** Paper: 로드된 청크, 아니면 불러와 기다린다({@link #getChunk} 과 같은 규칙). */
    public final LevelChunk getChunkAtMainThread(int x, int z) {
        LevelChunk now = getChunkNow(x, z);
        return now != null ? now : (LevelChunk) getChunk(x, z, ChunkStatus.FULL, true);
    }

    /** 바닐라 ServerChunkCache#blockChanged: 그 칸을 틱 끝 변경 방송에 넣는다(T-204 — 주인이 아닌 스레드는 주인 작업으로, {@code NmsEffects}). */
    public void blockChanged(net.minecraft.core.BlockPos pos) {
        org.domi.furnace.compat.nms.NmsEffects.run(level, pos, org.domi.furnace.compat.nms.NmsEffects.BLOCK_CHANGED, 0, 0, 0, 0L, "ServerChunkCache#blockChanged");
    }

    /** Paper: 월드의 시야 거리(ChunkMap#setViewDistance). Furnace 는 서버 전체 값이라 {@code World#setViewDistance} 와 같다. */
    public void setViewDistance(int viewDistance) {
        chunkMap.setViewDistance(viewDistance);
    }

    /** Paper: 월드의 시뮬레이션 거리. {@code World#setSimulationDistance} 와 같다. */
    public void setSimulationDistance(int simulationDistance) { level.getWorld().setSimulationDistance(simulationDistance); }

    /** 지금 로드돼 있는가(아무 스레드, 기다리지 않음). */
    @Override
    public boolean hasChunk(int x, int z) { return NmsChunks.bridge().isLoaded(level.getWorld().furnaceHandle(), x, z); }

    @Override
    public int getLoadedChunksCount() { return level.getWorld().furnaceHandle().loadedChunkCount(); }

    private volatile net.minecraft.world.level.storage.DimensionDataStorage dataStorage;

    /**
     * 바닐라 getGenerator: 청크 지도 생성 문맥의 생성기(같은 월드는 같은 객체, T-203). 플러그인이 생성 문맥을 바꿔 끼웠으면 그 생성기다(Paper 와 같다 —
     * 원래 생성기는 {@code chunkMap.furnaceNativeGenerator()}).
     */
    public net.minecraft.world.level.chunk.ChunkGenerator getGenerator() { return chunkMap.generator(); }

    private volatile net.minecraft.world.level.levelgen.RandomState randomState;

    /** 바닐라 randomState: 이 월드 생성기의 난수 상태(같은 월드는 같은 객체, T-211 2단계 — 전체 껍데기면 Paper create 로 만든 진짜 상태). */
    public net.minecraft.world.level.levelgen.RandomState randomState() {
        var r = randomState;
        if (r == null) {
            synchronized (this) {
                r = randomState;
                if (r == null) randomState = r = org.domi.furnace.compat.nms.NmsRandomStates.create(level.getWorld().furnaceHandle());
            }
        }
        return r;
    }

    /**
     * 바닐라 getDataStorage: 이 차원의 플러그인 저장 데이터 묶음(같은 레벨은 같은 객체). 서버 월드는 그 차원의 data 폴더에 서버 저장 차례로 쓴다
     * ({@link net.minecraft.world.level.storage.DimensionDataStorage} 설명), 따로 떨어진 레벨은 폴더 없이 캐시만.
     */
    public net.minecraft.world.level.storage.DimensionDataStorage getDataStorage() {
        var d = dataStorage;
        if (d == null) {
            synchronized (this) {
                d = dataStorage;
                if (d == null) dataStorage = d = openDataStorage();
            }
        }
        return d;
    }

    private net.minecraft.world.level.storage.DimensionDataStorage openDataStorage() {
        if (level.furnaceScratch()) return new net.minecraft.world.level.storage.DimensionDataStorage(null, null);
        var world = level.getWorld().furnaceHandle();
        var d = new net.minecraft.world.level.storage.DimensionDataStorage(world.folder().resolve("data").toFile(), null);
        NmsChunks.bridge().onSavedDataSave(world, d::furnaceSaveNow);
        return d;
    }

    /**
     * 바닐라 pollTask: 주 스레드가 청크 작업 하나를 돌렸으면 참. Furnace 의 청크 작업은 region·생성 스레드가 돌리고 주 스레드가 대신 돌려 줄 것이 없다 — 늘 거짓
     * (FAWE {@code //regen} 은 거짓이면 그 틱의 펌프를 멈춘다).
     */
    public boolean pollTask() { return false; }

    /**
     * 바닐라 close(save): 청크 공급원을 닫는다. 플러그인이 만든 따로 떨어진 레벨(임시 월드, T-203)이면 그 월드를 버린다(save 와 무관하게 저장하지 않는다 —
     * 그 레벨은 저장하지 않는다). 서버 월드는 이 길로 닫지 않는다(월드 내리기는 Bukkit unloadWorld).
     */
    public void close(boolean save) {
        if (!level.furnaceScratch()) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("ServerChunkCache#close", "server worlds are unloaded with Bukkit#unloadWorld, not by closing their chunk source");
        }
        level.furnaceCloseScratch();
    }

    @Override
    public String toString() { return "ServerChunkCache: " + getLoadedChunksCount(); }
}

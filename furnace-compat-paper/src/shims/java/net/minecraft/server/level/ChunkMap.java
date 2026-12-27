package net.minecraft.server.level;

import java.util.ArrayList;
import java.util.List;
import io.papermc.paper.configuration.WorldConfiguration.Entities.Spawning.DuplicateUUID.DuplicateUUIDMode;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;

/**
 * 청크 지도(Mojang 이름 shim, N2b-6): {@code ServerChunkCache.chunkMap}. 청크 자리 찾기와 그 청크를 받는 플레이어 목록만 있다(엔티티 추적기 등은 N3a).
 */
class ChunkMap {

    public static final int MAX_VIEW_DISTANCE = 32;

    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(ChunkMap.class);

    /** 바닐라(Paper 가 공개): 이 지도가 속한 월드. */
    public final ServerLevel level;

    /** 바닐라 ChunkMap.storageName(Paper 가 둠): 차원 저장 폴더 이름 — 오버월드는 월드 폴더, 네더 DIM-1, 엔드 DIM1, 그 밖은 차원 키의 경로(서버 저장 로그와 같은 이름). */
    private final String storageName;

    /** 바닐라: 이 월드의 시야 거리(2~32로 맞춘 값). */
    int viewDistance;

    /**
     * 바닐라(Paper 가 공개): 이 레벨의 청크를 만드는 생성기. 플러그인이 이 칸을 바꿔 생성기를 갈아 끼우면(Terra) 호환 계층이 WorldInitEvent 뒤에 알아보고
     * 서버 생성 단계에 잇는다(NmsGeneratorSwap).
     */
    public net.minecraft.world.level.chunk.ChunkGenerator generator;
    /** Furnace: 레벨을 만들 때의 생성기(바꿔 끼우기 전) — 바꿔 끼운 생성기가 부르는 "원래 생성기". */
    private final net.minecraft.world.level.chunk.ChunkGenerator furnaceNativeGenerator;

    /**
     * 바닐라(Paper 공개) 엔티티 추적 표: 엔티티 번호 → 그 엔티티의 추적 보기({@link TrackedEntity}). 서버 추적기를 비추는 지도다
     * ({@link org.domi.furnace.compat.nms.NmsTrackedEntities} — 이 레벨에서 추적되는 엔티티만). 플러그인이 만든 추적기를 넣어 바꿔 끼울 수 있다.
     */
    public final it.unimi.dsi.fastutil.ints.Int2ObjectMap<TrackedEntity> entityMap = new org.domi.furnace.compat.nms.NmsTrackedEntities(this);

    /** 바닐라: 이 레벨의 빛 엔진·관심 지점 저장소(ServerLevel 이 쥔 것과 같은 객체). */
    private final ThreadedLevelLightEngine lightEngine;
    private final net.minecraft.world.entity.ai.village.poi.PoiManager poiManager;

    /** 바닐라: 오버월드의 저장 데이터(옛 구조물 자료를 청크를 올릴 때 읽는다). */
    private final java.util.function.Supplier<net.minecraft.world.level.storage.DimensionDataStorage> overworldDataStorage =
            () -> MinecraftServer.getServer().overworld().getChunkSource().getDataStorage();

    /** 바닐라 저장된 청크 종류 표. Paper(moonrise)는 불러오기를 다른 길로 옮겨 이 표를 스스로 채우지 않는다 — {@code markPosition} 류가 쓰는 이 객체의 표. */
    private final it.unimi.dsi.fastutil.longs.Long2ByteMap chunkTypeCache = new it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap();

    ChunkMap(ServerLevel level, ThreadedLevelLightEngine lightEngine) {
        this(level, lightEngine, net.minecraft.world.level.chunk.ChunkGenerator.of(level.getWorld().furnaceHandle()));
    }

    /** 이 생성기를 원래 생성기로 삼는 지도(플러그인이 임시 레벨에 붙인 청크 공급원). */
    ChunkMap(ServerLevel level, ThreadedLevelLightEngine lightEngine, net.minecraft.world.level.chunk.ChunkGenerator generator) {
        super(org.domi.furnace.compat.nms.NmsLevelStorages.folder(level, org.domi.furnace.api.internal.ChunkInternals.STORED_CHUNK),
                net.minecraft.util.datafix.DataFixers.getDataFixer(), org.domi.furnace.compat.nms.NmsLevelStorages.sync());
        org.domi.furnace.compat.nms.NmsLevelStorages.bind(regionFileCache, level, org.domi.furnace.api.internal.ChunkInternals.STORED_CHUNK);
        this.level = level;
        this.lightEngine = lightEngine;
        this.poiManager = level.getPoiManager();
        this.storageName = storageNameOf(level.getWorld());
        this.viewDistance = net.minecraft.util.Mth.clamp(level.getWorld().getViewDistance(), 2, MAX_VIEW_DISTANCE);
        this.furnaceNativeGenerator = generator;
        this.generator = furnaceNativeGenerator;
    }

    /** Paper: 청크 저장소는 청크 공급원이 닫는다. */
    @Override
    public void close() throws java.io.IOException { throw new UnsupportedOperationException("Use ServerChunkCache#close"); }

    /** 바닐라 ChunkMap#getStorageName. */
    public String getStorageName() { return storageName; }

    private static String storageNameOf(org.bukkit.craftbukkit.CraftWorld w) {
        return switch (w.getEnvironment()) {
            case NORMAL -> w.getKey().getKey().equals("overworld") ? w.getWorldFolder().getName() : w.getKey().getKey();
            case NETHER -> "DIM-1";
            case THE_END -> "DIM1";
            default -> w.getKey().getKey();
        };
    }

    /** 바닐라 generator(바꿔 끼웠으면 그 생성기 — Paper ServerChunkCache#getGenerator 와 같다). */
    protected net.minecraft.world.level.chunk.ChunkGenerator generator() { return generator; }

    private volatile net.minecraft.world.level.chunk.ChunkGeneratorStructureState furnaceGeneratorState;

    /**
     * 바닐라 generatorState: 이 레벨의 구조물 배치 상태(레벨을 만들 때의 생성기 것 — 뒤에 생성기를 바꿔 끼워도 그대로다). 같은 레벨은 같은 객체.
     * 읽는 플러그인만 쓰므로 처음 부를 때 만든다. 요새 고리 자리는 바닐라처럼 물을 때 따로 계산한다.
     */
    protected net.minecraft.world.level.chunk.ChunkGeneratorStructureState generatorState() {
        var s = furnaceGeneratorState;
        if (s != null) return s;
        synchronized (this) {
            if (furnaceGeneratorState == null) {
                net.minecraft.resources.ResourceKey<net.minecraft.core.Registry<net.minecraft.world.level.levelgen.structure.StructureSet>> sets =
                        net.minecraft.resources.ResourceKey.createRegistryKey(new net.minecraft.resources.ResourceLocation("worldgen/structure_set"));
                furnaceGeneratorState = furnaceNativeGenerator.createState(level.registryAccess().lookupOrThrow(sets), level.getChunkSource().randomState(), level.getSeed(), level.spigotConfig);
            }
            return furnaceGeneratorState;
        }
    }

    /** 호환 모듈 전용: {@link #generatorState}. */
    public net.minecraft.world.level.chunk.ChunkGeneratorStructureState furnaceStructureState() { return generatorState(); }

    /** 호환 모듈 전용: 레벨을 만들 때의 생성기(바꿔 끼우기 전). */
    public net.minecraft.world.level.chunk.ChunkGenerator furnaceNativeGenerator() { return furnaceNativeGenerator; }

    /** 로드된 청크의 자리(바닐라: 보이는 청크 자리 표). 아니면 null. 아무 스레드. */
    public ChunkHolder getVisibleChunkIfPresent(long pos) {
        int x = ChunkPos.getX(pos), z = ChunkPos.getZ(pos);
        var holder = level.furnaceChunkScheduler().chunkHolderManager.getChunkHolder(x, z);
        return holder == null ? null : holder.vanillaChunkHolder;
    }

    /** {@link #getVisibleChunkIfPresent} 와 같다(Furnace 는 갱신 중 자리 표를 따로 두지 않는다). */
    public ChunkHolder getUpdatingChunkIfPresent(long pos) { return getVisibleChunkIfPresent(pos); }

    /**
     * 그 청크를 받은 플레이어(서버가 접속마다 보낸 청크 목록 그대로). onlyOnWatchDistanceEdge 면 Paper 처럼 시야 끝인 플레이어만({@link #isChunkOnTrackedBorder}).
     */
    public List<ServerPlayer> getPlayers(ChunkPos pos, boolean onlyOnWatchDistanceEdge) {
        List<ServerPlayer> out = new ArrayList<>();
        for (var p : level.getWorld().getPlayers()) {
            ServerPlayer player = ((org.bukkit.craftbukkit.entity.CraftPlayer) p).getHandle();
            if (furnaceTracked(player, pos.x, pos.z) && (!onlyOnWatchDistanceEdge || isChunkOnTrackedBorder(player, pos.x, pos.z))) out.add(player);
        }
        return out;
    }

    /** 바닐라(Paper): 그 플레이어가 이 청크를 받았는가. 아무 스레드. */
    boolean furnaceTracked(ServerPlayer player, int chunkX, int chunkZ) {
        return player.level() == level && player.getBukkitEntity().furnaceHandle().hasSentChunk(chunkX, chunkZ);
    }

    /** Paper: 이 청크와 둘레 8개 가운데 안 받은 것이 있는가(시야의 끝). */
    private boolean isChunkOnTrackedBorder(ServerPlayer player, int chunkX, int chunkZ) {
        for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) if (!furnaceTracked(player, chunkX + dx, chunkZ + dz)) return true;
        return false;
    }

    /** 바닐라: 이 월드의 시야 거리를 바꾼다(2~32 로 맞춘다). Furnace 는 서버 전체 값이라 {@code World#setViewDistance} 와 같다. */
    public void setViewDistance(int watchDistance) {
        int d = net.minecraft.util.Mth.clamp(watchDistance, 2, MAX_VIEW_DISTANCE);
        if (d == viewDistance) return;
        viewDistance = d;
        level.getWorld().setViewDistance(d);
    }

    public void setTickViewDistance(int distance) { level.setTickViewDistance(distance); }

    public void setSendViewDistance(int distance) { level.setSendViewDistance(distance); }

    // ------------------------------------------------------------------ 플레이어 자리(서버가 스스로 따라간다)

    /**
     * 바닐라: 플레이어가 다른 구역으로 옮긴 것을 시야·추적에 반영한다. 서버가 플레이어 틱마다 스스로 하므로 접속 중인 플레이어면 할 일이 없다
     * (플러그인이 위치를 바꾼 뒤 불러도 된다). 접속하지 않은 플레이어 객체는 청크를 받을 접속이 없다.
     */
    public void move(ServerPlayer player) {}

    /** 이 레벨 청크들의 거리(티켓) 관리자. */
    public final ChunkDistanceManager distanceManager = new ChunkDistanceManager(null, null);

    public DistanceManager getDistanceManager() { return distanceManager; }

    /** 바닐라: 청크 지도에 묶인 거리 관리자. 실행기는 쓰지 않는다(Paper 도 그렇다). */
    public class ChunkDistanceManager extends DistanceManager {

        protected ChunkDistanceManager(java.util.concurrent.Executor workerExecutor, java.util.concurrent.Executor mainThreadExecutor) {
            super(workerExecutor, mainThreadExecutor, ChunkMap.this);
        }

        @Override
        protected boolean isChunkToRemove(long pos) { throw new UnsupportedOperationException(); }

        @Override
        protected ChunkHolder getChunk(long pos) { return getUpdatingChunkIfPresent(pos); }

        @Override
        protected ChunkHolder updateChunkScheduling(long pos, int level, ChunkHolder holder, int oldLevel) { throw new UnsupportedOperationException(); }
    }

    /** 바닐라: 이 청크 가운데에서 128칸 안에 관전자 아닌 플레이어가 있는가. */
    public boolean anyPlayerCloseEnoughForSpawning(ChunkPos pos) { return anyPlayerCloseEnoughForSpawning(pos, false); }

    /** Paper: reducedRange 면 거리를 플레이어마다의 스폰 반경(이벤트가 바꾼 값, 없으면 월드 설정)으로 본다. 취소된 플레이어를 만나면 거짓이다(Paper 와 같다). */
    boolean anyPlayerCloseEnoughForSpawning(ChunkPos pos, boolean reducedRange) {
        int radius = Math.min(Math.min(level.spigotConfig.mobSpawnRange, level.spigotConfig.viewDistance), 8);
        double cx = (pos.x << 4) + 8, cz = (pos.z << 4) + 8;
        for (ServerPlayer p : level.players()) {
            double range = 16384.0;
            if (reducedRange) {
                var event = p.playerNaturallySpawnedEvent;
                if (event != null && event.isCancelled()) return false;
                int blocks = (event == null ? radius : event.getSpawnRadius()) << 4;
                range = (double) blocks * blocks;
            }
            if (p.isSpectator()) continue;
            double dx = cx - p.getX(), dz = cz - p.getZ();
            if (dx * dx + dz * dz < range) return true;
        }
        return false;
    }

    /** 바닐라 randomState: 이 월드 생성기의 난수 상태. */
    protected net.minecraft.world.level.levelgen.RandomState randomState() { return level.getChunkSource().randomState(); }

    /** Furnace: {@code playerMobDistanceMap} 자리에 마지막으로 만들어 준 표({@link org.domi.furnace.compat.nms.NmsPlayerAreaMaps}). */
    public final java.util.concurrent.atomic.AtomicReferenceArray<java.lang.ref.WeakReference<org.domi.furnace.compat.nms.NmsPlayerAreaMaps.Built>> furnaceAreas =
            new java.util.concurrent.atomic.AtomicReferenceArray<>(org.domi.furnace.compat.nms.NmsPlayerAreaMaps.KINDS);

    /**
     * Paper: 몹 하나를 틱 거리 안에 둔 플레이어마다 그 종류의 몹 수를 하나 올린다. Paper 는 거리 표(playerMobDistanceMap — 틱 거리의 정사각형)로 찾고
     * 여기서는 같은 정사각형을 그 자리에서 견준다.
     */
    public void updatePlayerMobTypeMap(net.minecraft.world.entity.Entity entity) {
        if (!level.paperConfig().entities.spawning.perPlayerMobSpawns) return;
        int index = entity.getType().getCategory().ordinal();
        ChunkPos at = entity.chunkPosition();
        for (ServerPlayer p : level.players()) {
            ChunkPos c = p.chunkPosition();
            if (Math.max(Math.abs(c.x - at.x), Math.abs(c.z - at.z)) <= p.getBukkitEntity().getSimulationDistance()) p.mobCounts[index]++;
        }
    }

    /** Paper: 이 플레이어 둘레의 그 종류 몹 수(쉬는 수를 더한 것). 이번 틱에 아직 안 셌으면 먼저 센다. */
    public int getMobCountNear(ServerPlayer player, net.minecraft.world.entity.MobCategory category) {
        level.getChunkSource().getLastSpawnState();
        return player.mobCounts[category.ordinal()] + player.mobBackoffCounts[category.ordinal()];
    }

    /**
     * 바닐라 getPlayersCloseForSpawning(몹 수 상한 계산 LocalMobCapCalculator 가 부른다): 이 레벨의 관전자 아닌 플레이어 가운데 청크 가운데(블록 8, 8)에서
     * 수평 거리 제곱이 16384(128칸) 미만인 이, 플레이어 지도 순서. 바닐라는 먼저 거리 관리자(플레이어 둘레 청크 표)로 거르지만 128칸이 더 좁아 결과는 같다.
     */
    public List<ServerPlayer> getPlayersCloseForSpawning(ChunkPos pos) {
        com.google.common.collect.ImmutableList.Builder<ServerPlayer> out = com.google.common.collect.ImmutableList.builder();
        double cx = (pos.x << 4) + 8, cz = (pos.z << 4) + 8;
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) continue;
            double dx = cx - p.getX(), dz = cz - p.getZ();
            if (dx * dx + dz * dz < 16384.0) out.add(p);
        }
        return out.build();
    }

    /**
     * 바닐라 ChunkStorage#read(NMS shim 5e — voxy): 디스크에 저장된 그 청크의 NBT 그대로(옛 판 올림 없이), 없으면 빈 값. 서버의 IO 차례에서 읽어 앞서 넣은
     * 저장 뒤에 선다. 바닐라처럼 기다리지 않는 future 다(Paper 는 부른 스레드에서 막고 읽어 끝난 future 를 준다). 읽기 실패는 실패한 future. 아무 스레드.
     */
    public java.util.concurrent.CompletableFuture<java.util.Optional<net.minecraft.nbt.CompoundTag>> read(ChunkPos pos) {
        return org.domi.furnace.compat.nms.NmsStorage.read(level, org.domi.furnace.api.internal.ChunkInternals.STORED_CHUNK, pos.x, pos.z, "ChunkMap#read")
                .thenApply(java.util.Optional::ofNullable);
    }

    /** Paper: 저장된 그 청크의 NBT(없으면 null)를 부른 스레드에서 기다려 읽는다. 아무 스레드. */
    public net.minecraft.nbt.CompoundTag readSync(ChunkPos pos) throws java.io.IOException {
        return io.papermc.paper.chunk.system.io.RegionFileIOThread.loadData(level, pos.x, pos.z,
                io.papermc.paper.chunk.system.io.RegionFileIOThread.RegionFileType.CHUNK_DATA,
                io.papermc.paper.chunk.system.io.RegionFileIOThread.getIOBlockingPriorityForCurrentThread());
    }

    /** Paper: 저장된 그 청크의 NBT 를 바꾼다(null 이면 지운다) — 서버의 IO 차례에 넣고 기다리지 않는다. 아무 스레드. */
    public void write(ChunkPos pos, net.minecraft.nbt.CompoundTag tag) {
        io.papermc.paper.chunk.system.io.RegionFileIOThread.scheduleSave(level, pos.x, pos.z, tag,
                io.papermc.paper.chunk.system.io.RegionFileIOThread.RegionFileType.CHUNK_DATA);
    }

    /** Paper: 지금까지 넣은 지역 파일 읽기·쓰기가 끝날 때까지 기다린다(모든 월드). */
    public void flushWorker() { io.papermc.paper.chunk.system.io.RegionFileIOThread.flush(); }

    /** 바닐라: 그 청크들의 바이옴을 다시 보낸다 — Furnace 는 청크를 통째로 다시 보낸다(Paper World#refreshChunk). */
    public void resendBiomesForChunks(List<net.minecraft.world.level.chunk.ChunkAccess> chunks) {
        for (var c : chunks) level.getWorld().refreshChunk(c.getPos().x, c.getPos().z);
    }

    /**
     * Paper(공개로 넓힘): 그 엔티티를 추적하는 플레이어(자기 자신 제외)에게 패킷 — 추적 목록은 서버의 것({@code Internals#trackingPlayers}), 보내기는 접속마다
     * {@code connection.send}(패킷 라이브러리가 가로챌 수 있는 같은 길). 월드에 없는 엔티티는 Paper 처럼 추적 표에 없어 아무것도 하지 않는다.
     */
    public void broadcast(net.minecraft.world.entity.Entity entity, net.minecraft.network.protocol.Packet<?> packet) {
        send(entity, packet, false);
    }

    /** Paper: {@link #broadcast} 에 더해 엔티티가 플레이어면 그 자신에게도(추적 중일 때만 — 월드에 있는 플레이어는 늘 추적된다). */
    protected void broadcastAndSend(net.minecraft.world.entity.Entity entity, net.minecraft.network.protocol.Packet<?> packet) {
        send(entity, packet, true);
    }

    private static void send(net.minecraft.world.entity.Entity entity, net.minecraft.network.protocol.Packet<?> packet, boolean andSelf) {
        org.domi.furnace.api.entity.Entity handle;
        try {
            handle = entity.getBukkitEntity().furnaceHandle();
        } catch (org.domi.furnace.compat.nms.UnsupportedNmsCall notInWorld) {
            return;
        }
        var players = MinecraftServer.getServer().getPlayerList();
        for (java.util.UUID id : org.domi.furnace.compat.CompatInternals.get().trackingPlayers(handle)) {
            ServerPlayer p = players.getPlayer(id);
            if (p != null) p.connection.send(packet);
        }
        if (andSelf && entity instanceof ServerPlayer self) self.connection.send(packet);
    }

    /**
     * 바닐라: 그 엔티티를 추적 표에 넣어 둘레 플레이어에게 보인다. 서버가 레벨에 넣을 때 스스로 하므로, 플러그인이 부를 일은 {@link #removeEntity} 로
     * 뺀 것을 다시 넣을 때다. Paper 처럼 이미 들어 있거나 이 레벨에 없는 엔티티면 오류를 적고 그만둔다.
     */
    public void addEntity(net.minecraft.world.entity.Entity entity) {
        org.spigotmc.AsyncCatcher.catchOp("entity track");
        boolean contained = entityMap.containsKey(entity.getId());
        if (!org.domi.furnace.compat.nms.NmsEntityFields.valid(entity) || entity.level() != level || contained) {
            LOGGER.error("Illegal ChunkMap::addEntity for world " + level.getWorld().getName() + ": " + entity
                    + (contained ? " ALREADY CONTAINED (This would have crashed your server)" : ""), new Throwable());
            return;
        }
        furnaceTracking(entity, org.domi.furnace.api.internal.Internals.TRACKER_ATTACH, "ChunkMap#addEntity");
    }

    /**
     * 바닐라: 그 엔티티를 추적 표에서 뺀다 — 보던 플레이어에게 지우고, 다시 넣을 때까지 아무에게도 보이지 않는다. 플레이어면 그 플레이어가 보던 엔티티와
     * 받던 청크도 잃는다.
     */
    protected void removeEntity(net.minecraft.world.entity.Entity entity) {
        org.spigotmc.AsyncCatcher.catchOp("entity untrack");
        if (((org.domi.furnace.compat.nms.NmsTrackedEntities) entityMap).dropOwn(entity.getId())) return;   // 플러그인이 끼운 추적기 — 서버 추적기는 이미 빠져 있다
        furnaceTracking(entity, org.domi.furnace.api.internal.Internals.TRACKER_DETACH, "ChunkMap#removeEntity");
    }

    /** 호환 모듈 전용: 서버 추적기에서 빼거나(DETACH) 다시 넣는다(ATTACH). */
    public void furnaceTracking(net.minecraft.world.entity.Entity entity, int op, String what) {
        var handle = entity.furnaceHandleOrNull();
        if (handle == null) return;
        var internals = org.domi.furnace.compat.CompatInternals.get();
        if (entity instanceof ServerPlayer) {
            internals.trackerEdit(handle, null, op);
            return;
        }
        org.domi.furnace.compat.nms.NmsEntities.call(level.getWorld().furnaceHandle(), handle, what, () -> {
            internals.trackerEdit(handle, null, op);
            return null;
        });
    }

    /** 호환 모듈 전용: 서버가 그 엔티티를 추적하는가(추적 표에 들어 있는가). 아무 스레드. */
    public static boolean furnaceIsTracked(net.minecraft.world.entity.Entity entity) {
        var handle = entity.furnaceHandleOrNull();
        return handle != null && org.domi.furnace.compat.CompatInternals.get().tracked(handle);
    }

    /** 바닐라: 틱 단계까지 만든 청크 수(스폰 준비 진행률용). Paper 는 이 수를 올리는 곳이 없어 늘 0 이다. */
    public int getTickingGenerated() { return 0; }

    /**
     * Paper: 같은 UUID 의 엔티티가 이미 이 레벨에 있을 때 설정(entities.spawning.duplicate-uuid)대로 한다. 넣으려던 엔티티를 버렸으면 참,
     * 새 UUID 를 주었거나 겹치지 않으면 거짓.
     */
    public static boolean checkDupeUUID(ServerLevel level, net.minecraft.world.entity.Entity entity) {
        var settings = level.paperConfig().entities.spawning.duplicateUuid;
        var mode = settings.mode;
        if (mode != DuplicateUUIDMode.WARN && mode != DuplicateUUIDMode.DELETE && mode != DuplicateUUIDMode.SAFE_REGEN) return false;
        net.minecraft.world.entity.Entity other = level.getEntity(entity.getUUID());
        if (other == null || other == entity) return false;
        if (mode == DuplicateUUIDMode.SAFE_REGEN && !other.isRemoved() && (other.getType() == entity.getType() || !other.getType().canSerialize() && !entity.getType().canSerialize())
                && entity.getBukkitEntity().getLocation().distance(other.getBukkitEntity().getLocation()) < settings.safeRegenDeleteRange) {
            if (ServerLevel.DEBUG_ENTITIES) LOGGER.warn("[DUPE-UUID] Duplicate UUID found used by " + other + ", deleted entity " + entity + " because it was near the duplicate and likely an actual duplicate. See https://github.com/PaperMC/Paper/issues/1223 for discussion on what this is about.");
            entity.discard();
            return true;
        }
        if (other.isRemoved()) return false;
        if (mode == DuplicateUUIDMode.DELETE) {
            if (ServerLevel.DEBUG_ENTITIES) LOGGER.warn("[DUPE-UUID] Duplicate UUID found used by " + other + ", deleted entity " + entity + ". See https://github.com/PaperMC/Paper/issues/1223 for discussion on what this is about.");
            entity.discard();
            return true;
        }
        if (mode == DuplicateUUIDMode.SAFE_REGEN) {
            entity.setUUID(java.util.UUID.randomUUID());
            if (ServerLevel.DEBUG_ENTITIES) LOGGER.warn("[DUPE-UUID] Duplicate UUID found used by " + other + ", regenerated UUID for " + entity + ". See https://github.com/PaperMC/Paper/issues/1223 for discussion on what this is about.");
        } else if (ServerLevel.DEBUG_ENTITIES) {
            LOGGER.warn("[DUPE-UUID] Duplicate UUID found used by " + other + ", doing nothing to " + entity + ". See https://github.com/PaperMC/Paper/issues/1223 for discussion on what this is about.");
        }
        return false;
    }

    /** 호환 모듈 전용: 그 엔티티의 추적 보기(지도가 만든다). */
    public TrackedEntity furnaceTracked(net.minecraft.world.entity.Entity entity) { return new TrackedEntity(entity); }

    /**
     * 바닐라 ChunkMap$TrackedEntity(Paper 공개)의 서버 보기: 엔티티 하나와 그것을 보는 접속(seenBy — 서버 추적기의 지금 보는 사람, 자기 자신 제외).
     * 같음은 바닐라처럼 엔티티 번호로 본다. 방송은 {@link ChunkMap#broadcast} 와 같은 길이다.
     */
    @org.domi.furnace.compat.nms.NmsInheritable
    public class TrackedEntity {
        final net.minecraft.world.entity.Entity entity;

        /** 바닐라 seenBy: 이 엔티티를 보는 플레이어의 접속(읽기 전용 보기 — 읽을 때마다 서버 추적 목록). 아무 스레드. */
        public final java.util.Set<net.minecraft.server.network.ServerPlayerConnection> seenBy;

        /** 바닐라 serverEntity: 서버 추적기를 비추는 엔티티마다 하나인 ServerEntity(엔티티 추적 E3 — 스폰 묶음·마지막으로 보낸 값). */
        public final net.minecraft.server.level.ServerEntity serverEntity;

        /** 바닐라: 추적 거리(칸, 방송 비율을 곱하기 전). */
        private final int range;
        /** 바닐라: 마지막으로 본 구역 자리. */
        net.minecraft.core.SectionPos lastSectionPos;
        /** Paper: 마지막으로 훑은 둘레 플레이어 묶음. */
        private com.destroystokyo.paper.util.misc.PooledLinkedHashSets.PooledObjectLinkedOpenHashSet<ServerPlayer> lastTrackerCandidates;
        /** 플러그인이 바닐라 생성자로 만든 추적기 — 보는 사람 목록·보낼 것을 스스로 갖는다. 아니면 서버 추적기의 보기. */
        private final boolean own;

        /**
         * 바닐라 생성자: 플러그인이 만든 추적기. 서버 추적기와 따로 자기 {@link #seenBy} 를 갖고, 몸통은 Paper 것 그대로 돈다. {@link ChunkMap#entityMap} 에 넣으면
         * 서버 추적기 대신 이것이 그 엔티티를 보인다({@link org.domi.furnace.compat.nms.NmsTrackedEntities#put}).
         */
        public TrackedEntity(net.minecraft.world.entity.Entity entity, int maxDistance, int tickInterval, boolean alwaysUpdateVelocity) {
            this.own = true;
            this.entity = entity;
            this.range = maxDistance;
            this.lastSectionPos = net.minecraft.core.SectionPos.of(entity.blockPosition());
            this.seenBy = java.util.concurrent.ConcurrentHashMap.newKeySet();   // 방송은 다른 region 스레드에서도 부른다
            this.serverEntity = new net.minecraft.server.level.ServerEntity(level, entity, tickInterval, alwaysUpdateVelocity, this::broadcast, seenBy);
        }

        TrackedEntity(net.minecraft.world.entity.Entity entity) {
            this.own = false;
            this.entity = entity;
            this.range = org.spigotmc.TrackingRange.getEntityTrackingRange(entity, org.domi.furnace.compat.nms.NmsEntityTypeFields.clientTrackingRange(entity.getType()) * 16);
            this.lastSectionPos = net.minecraft.core.SectionPos.of(entity.blockPosition());
            this.seenBy = new SeenBy(entity);
            this.serverEntity = org.domi.furnace.compat.nms.NmsServerEntity.of(level, entity, p -> send(entity, p, false), seenBy);
        }

        /** 바닐라 broadcast: 보는 사람 모두에게. */
        public void broadcast(net.minecraft.network.protocol.Packet<?> packet) {
            if (own) for (net.minecraft.server.network.ServerPlayerConnection c : seenBy) c.send(packet);
            else send(entity, packet, false);
        }

        /** 바닐라 broadcastAndSend: 보는 사람과, 엔티티가 플레이어면 자기 자신에게도. */
        public void broadcastAndSend(net.minecraft.network.protocol.Packet<?> packet) {
            if (!own) {
                send(entity, packet, true);
                return;
            }
            broadcast(packet);
            if (entity instanceof ServerPlayer p) p.connection.send(packet);
        }

        /** 바닐라 updatePlayer: 그 플레이어에 대해 보임을 지금 다시 정한다(보이면 스폰 묶음, 안 보이면 지움). 엔티티를 가진 스레드에서 돈다. */
        public void updatePlayer(ServerPlayer player) {
            if (own) ownUpdatePlayer(player);
            else edit(player, org.domi.furnace.api.internal.Internals.TRACKER_UPDATE, "ChunkMap$TrackedEntity#updatePlayer");
        }

        @org.domi.furnace.compat.nms.NmsPaperBody("updatePlayer")
        private void ownUpdatePlayer(ServerPlayer player) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("ChunkMap$TrackedEntity#updatePlayer", "a tracker made by a plugin needs the Paper method bodies of the full shells");
        }

        /** 바닐라 updatePlayers. */
        public void updatePlayers(List<ServerPlayer> players) {
            for (ServerPlayer p : players) updatePlayer(p);
        }

        /** 바닐라 removePlayer: 보는 사람이면 빼고 그 플레이어에게 지운다. */
        public void removePlayer(ServerPlayer player) {
            if (own) {
                org.spigotmc.AsyncCatcher.catchOp("player tracker clear");
                if (seenBy.remove(player.connection)) serverEntity.removePairing(player);
                return;
            }
            edit(player, org.domi.furnace.api.internal.Internals.TRACKER_REMOVE, "ChunkMap$TrackedEntity#removePlayer");
        }

        /** 바닐라 broadcastRemoved: 보는 사람 모두에게 지운다(보는 사람 목록은 그대로 — 다시 보이게 하지 않는다). */
        public void broadcastRemoved() {
            if (own) {
                for (net.minecraft.server.network.ServerPlayerConnection c : seenBy) serverEntity.removePairing(c.getPlayer());
                return;
            }
            edit(null, org.domi.furnace.api.internal.Internals.TRACKER_REMOVED_ALL, "ChunkMap$TrackedEntity#broadcastRemoved");
        }

        /** 호환 모듈 전용: 이 추적기의 엔티티. */
        public final net.minecraft.world.entity.Entity furnaceEntity() { return entity; }

        /** 호환 모듈 전용: 플러그인이 만든 추적기인가. */
        public final boolean furnaceOwn() { return own; }

        /** 호환 모듈 전용: 보는 사람 모두를 removePlayer. */
        public final void furnaceClearPlayers() {
            if (own) {
                for (net.minecraft.server.network.ServerPlayerConnection c : seenBy) removePlayer(c.getPlayer());
                return;
            }
            var players = MinecraftServer.getServer().getPlayerList();
            for (java.util.UUID id : trackers()) {
                ServerPlayer p = players.getPlayer(id);
                if (p != null) removePlayer(p);
            }
        }

        private List<java.util.UUID> trackers() {
            var handle = entity.furnaceHandleOrNull();
            return handle == null ? List.of() : org.domi.furnace.compat.CompatInternals.get().trackingPlayers(handle);
        }

        /**
         * 서버 추적기에 맡긴다. 몹·물건은 엔티티를 가진 스레드에서(틱 스레드가 아니면 넘겨 기다린다 — NMS 엔티티 호출 규칙), 플레이어 대상은 관찰자 쪽이
         * 추적하므로 바로. 월드에 없는 엔티티는 Paper 처럼 추적 표에 없어 아무것도 하지 않는다.
         */
        private void edit(ServerPlayer viewer, int op, String what) {
            if (viewer == entity) return;   // 바닐라: 자기 자신은 추적하지 않는다
            var handle = entity.furnaceHandleOrNull();
            if (handle == null) return;
            org.domi.furnace.api.entity.Player v = null;
            if (viewer != null) {
                if (!(viewer.furnaceHandleOrNull() instanceof org.domi.furnace.api.entity.Player vp)) return;   // 접속하지 않은 플레이어 — 보는 사람이 될 수 없다
                v = vp;
            }
            var internals = org.domi.furnace.compat.CompatInternals.get();
            if (entity instanceof ServerPlayer) {
                internals.trackerEdit(handle, v, op);
                return;
            }
            org.domi.furnace.api.entity.Player fv = v;
            org.domi.furnace.compat.nms.NmsEntities.call(level.getWorld().furnaceHandle(), handle, what, () -> {
                internals.trackerEdit(handle, fv, op);
                return null;
            });
        }

        @Override
        public boolean equals(Object o) { return o instanceof TrackedEntity t && t.entity.getId() == entity.getId(); }

        @Override
        public int hashCode() { return entity.getId(); }
    }

    /** {@link TrackedEntity#seenBy} 의 보기: 서버 추적 목록(UUID)을 지금 접속으로. */
    private static final class SeenBy extends java.util.AbstractSet<net.minecraft.server.network.ServerPlayerConnection> {
        private final net.minecraft.world.entity.Entity entity;

        SeenBy(net.minecraft.world.entity.Entity entity) { this.entity = entity; }

        private List<net.minecraft.server.network.ServerPlayerConnection> now() {
            List<net.minecraft.server.network.ServerPlayerConnection> out = new ArrayList<>();
            var handle = entity.furnaceHandleOrNull();
            if (handle == null) return out;
            var players = MinecraftServer.getServer().getPlayerList();
            for (java.util.UUID id : org.domi.furnace.compat.CompatInternals.get().trackingPlayers(handle)) {
                ServerPlayer p = players.getPlayer(id);
                if (p != null && p.connection != null) out.add(p.connection);
            }
            return out;
        }

        @Override public java.util.Iterator<net.minecraft.server.network.ServerPlayerConnection> iterator() {
            return java.util.Collections.unmodifiableList(now()).iterator();
        }

        @Override public int size() { return now().size(); }

        @Override public boolean contains(Object o) { return now().contains(o); }
    }
}

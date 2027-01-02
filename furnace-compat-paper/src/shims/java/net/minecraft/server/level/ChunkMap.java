package net.minecraft.server.level;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;

/**
 * 청크 지도(Mojang 이름 shim, N2b-6): {@code ServerChunkCache.chunkMap}. 청크 자리 찾기와 그 청크를 받는 플레이어 목록만 있다(엔티티 추적기 등은 N3a).
 */
class ChunkMap {

    public static final int MIN_VIEW_DISTANCE = 2;
    public static final int MAX_VIEW_DISTANCE = 32;

    /** 바닐라(Paper 가 공개): 이 지도가 속한 월드. */
    public final ServerLevel level;

    /** 바닐라 ChunkMap.storageName(Paper 가 둠): 차원 저장 폴더 이름 — 오버월드는 월드 폴더, 네더 DIM-1, 엔드 DIM1, 그 밖은 차원 키의 경로(서버 저장 로그와 같은 이름). */
    private final String storageName;

    /** Paper: 월드의 서버 시야 거리(2~32로 맞춘 값) — {@code ServerChunkCache#setViewDistance} 가 바꾸면 따라 바뀐다. */
    public int serverViewDistance;

    /**
     * 바닐라(Paper 가 공개) 생성 문맥: 이 레벨의 청크를 만드는 생성기·구조물 템플릿·빛 엔진. 플러그인이 리플렉션으로 이 칸을 바꿔 생성기를 갈아 끼우면
     * (Terra) 호환 계층이 WorldInitEvent 뒤에 알아보고 서버 생성 단계에 잇는다(NmsGeneratorSwap). 주 스레드 우편함은 받지 않는다(부르면 UnsupportedNmsCall).
     */
    public final net.minecraft.world.level.chunk.status.WorldGenContext worldGenContext;
    /** Furnace: 레벨을 만들 때의 생성기(바꿔 끼우기 전) — 바꿔 끼운 생성기가 부르는 "원래 생성기". */
    private final net.minecraft.world.level.chunk.ChunkGenerator furnaceNativeGenerator;

    /**
     * 바닐라(Paper 공개) 엔티티 추적 표: 엔티티 번호 → 그 엔티티의 추적 보기({@link TrackedEntity}). 서버 추적기를 비추는 읽기 전용 지도다
     * ({@link org.domi.furnace.compat.nms.NmsTrackedEntities} — 이 레벨에서 추적되는 엔티티만, 넣기·빼기는 서버가 엔티티를 넣고 뺄 때만 바뀐다).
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
        super(org.domi.furnace.compat.nms.NmsLevelStorages.info(level, "chunk"),
                org.domi.furnace.compat.nms.NmsLevelStorages.folder(level, org.domi.furnace.api.internal.ChunkInternals.STORED_CHUNK),
                net.minecraft.util.datafix.DataFixers.getDataFixer(), org.domi.furnace.compat.nms.NmsLevelStorages.sync());
        org.domi.furnace.compat.nms.NmsLevelStorages.bind(moonrise$getRegionStorage(), level, org.domi.furnace.api.internal.ChunkInternals.STORED_CHUNK);
        this.level = level;
        this.lightEngine = lightEngine;
        this.poiManager = level.getPoiManager();
        this.storageName = storageNameOf(level.getWorld());
        this.serverViewDistance = Math.max(MIN_VIEW_DISTANCE, Math.min(MAX_VIEW_DISTANCE, level.getWorld().getViewDistance()));
        this.furnaceNativeGenerator = generator;
        this.worldGenContext = new net.minecraft.world.level.chunk.status.WorldGenContext(level, furnaceNativeGenerator,
                level.getStructureManager(), lightEngine, org.domi.furnace.compat.nms.NmsGeneratorSwap.MAIN_THREAD_EXECUTOR,
                new net.minecraft.world.level.chunk.LevelChunk.UnsavedListener() {
                    @Override public void setUnsaved(net.minecraft.world.level.ChunkPos pos) {}
                });   // 저장 표시는 서버 청크가 스스로 한다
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

    /** 바닐라 generator: 생성 문맥의 생성기(바꿔 끼웠으면 그 생성기 — Paper ServerChunkCache#getGenerator 와 같다). */
    protected net.minecraft.world.level.chunk.ChunkGenerator generator() { return worldGenContext.generator(); }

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
                        net.minecraft.resources.ResourceKey.createRegistryKey(net.minecraft.resources.ResourceLocation.withDefaultNamespace("worldgen/structure_set"));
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
            if (isChunkTracked(player, pos.x, pos.z) && (!onlyOnWatchDistanceEdge || isChunkOnTrackedBorder(player, pos.x, pos.z))) out.add(player);
        }
        return out;
    }

    /** 바닐라(Paper): 그 플레이어가 이 청크를 받았는가. 아무 스레드. */
    boolean isChunkTracked(ServerPlayer player, int chunkX, int chunkZ) {
        return player.level() == level && player.getBukkitEntity().isChunkSent(ChunkPos.asLong(chunkX, chunkZ));
    }

    /** Paper: 이 청크와 둘레 8개 가운데 안 받은 것이 있는가(시야의 끝). */
    private boolean isChunkOnTrackedBorder(ServerPlayer player, int chunkX, int chunkZ) {
        for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) if (!isChunkTracked(player, chunkX + dx, chunkZ + dz)) return true;
        return false;
    }

    /** 바닐라: 이 월드의 시야 거리를 바꾼다(2~32 로 맞춘다). */
    public void setServerViewDistance(int watchDistance) {
        int d = Math.max(MIN_VIEW_DISTANCE, Math.min(MAX_VIEW_DISTANCE, watchDistance));
        if (d != serverViewDistance) level.getChunkSource().setViewDistance(d);
    }

    // ------------------------------------------------------------------ 플레이어 자리(서버가 스스로 따라간다)

    /**
     * 바닐라: 플레이어가 다른 구역으로 옮긴 것을 시야·추적에 반영한다. 서버가 플레이어 틱마다 스스로 하므로 접속 중인 플레이어면 할 일이 없다
     * (플러그인이 위치를 바꾼 뒤 불러도 된다). 접속하지 않은 플레이어 객체는 청크를 받을 접속이 없다.
     */
    public void move(ServerPlayer player) {}

    /** 이 레벨 청크들의 거리(티켓) 관리자. */
    public final DistanceManager distanceManager = new DistanceManager(null, null);

    public net.minecraft.server.level.DistanceManager getDistanceManager() { return distanceManager; }

    /** 바닐라: 청크 지도에 묶인 거리 관리자. 실행기는 쓰지 않는다(Paper 도 그렇다). */
    public class DistanceManager extends net.minecraft.server.level.DistanceManager {

        protected DistanceManager(java.util.concurrent.Executor workerExecutor, java.util.concurrent.Executor mainThreadExecutor) {
            super(workerExecutor, mainThreadExecutor);
        }

        @Override
        public final ChunkMap moonrise$getChunkMap() { return ChunkMap.this; }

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

    /** Paper: 저장된 그 청크의 NBT 를 바꾼다(null 이면 지운다) — 서버의 IO 차례에 넣고 기다리지 않는다. Paper 와 같이 null 을 돌려준다. 아무 스레드. */
    public java.util.concurrent.CompletableFuture<Void> write(ChunkPos pos, java.util.function.Supplier<net.minecraft.nbt.CompoundTag> tag) {
        ca.spottedleaf.moonrise.patches.chunk_system.io.MoonriseRegionFileIO.scheduleSave(level, pos.x, pos.z, tag.get(),
                ca.spottedleaf.moonrise.patches.chunk_system.io.MoonriseRegionFileIO.RegionFileType.CHUNK_DATA);
        return null;
    }

    /** Paper: 지금까지 넣은 지역 파일 읽기·쓰기가 끝날 때까지 기다린다(모든 월드). */
    public void flushWorker() { ca.spottedleaf.moonrise.patches.chunk_system.io.MoonriseRegionFileIO.flush(level); }

    /** 바닐라: 그 청크들의 바이옴을 다시 보낸다 — Furnace 는 청크를 통째로 다시 보낸다(Paper World#refreshChunk). */
    public void resendBiomesForChunks(List<net.minecraft.world.level.chunk.ChunkAccess> chunks) {
        for (var c : chunks) level.getWorld().refreshChunk(c.getPos().x, c.getPos().z);
    }

    /**
     * Paper(공개로 넓힘): 그 엔티티를 추적하는 플레이어(자기 자신 제외)에게 패킷 — 추적 목록은 서버의 것({@code Internals#trackingPlayers}), 보내기는 접속마다
     * {@code connection.send}(패킷 라이브러리가 가로챌 수 있는 같은 길). 월드에 없는 엔티티는 Paper 처럼 추적 표에 없어 아무것도 하지 않는다.
     */
    public void sendToTrackingPlayers(net.minecraft.world.entity.Entity entity, net.minecraft.network.protocol.Packet<?> packet) {
        send(entity, packet, false);
    }

    /** Paper: {@link #sendToTrackingPlayers} 에 더해 엔티티가 플레이어면 그 자신에게도(추적 중일 때만 — 월드에 있는 플레이어는 늘 추적된다). */
    protected void sendToTrackingPlayersAndSelf(net.minecraft.world.entity.Entity entity, net.minecraft.network.protocol.Packet<?> packet) {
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

    /** 호환 모듈 전용: 그 엔티티의 추적 보기(지도가 만든다). */
    public TrackedEntity furnaceTracked(net.minecraft.world.entity.Entity entity) { return new TrackedEntity(entity); }

    /**
     * 바닐라 ChunkMap$TrackedEntity(Paper 공개)의 서버 보기: 엔티티 하나와 그것을 보는 접속(seenBy — 서버 추적기의 지금 보는 사람, 자기 자신 제외).
     * 같음은 바닐라처럼 엔티티 번호로 본다. 방송은 {@link ChunkMap#sendToTrackingPlayers} 와 같은 길이다.
     */
    public class TrackedEntity implements net.minecraft.server.level.ServerEntity.Synchronizer {
        final net.minecraft.world.entity.Entity entity;

        /** 바닐라 seenBy: 이 엔티티를 보는 플레이어의 접속(읽기 전용 보기 — 읽을 때마다 서버 추적 목록). 아무 스레드. */
        public final java.util.Set<net.minecraft.server.network.ServerPlayerConnection> seenBy;

        /** 바닐라 serverEntity: 서버 추적기를 비추는 엔티티마다 하나인 ServerEntity(엔티티 추적 E3 — 스폰 묶음·마지막으로 보낸 값). */
        public final net.minecraft.server.level.ServerEntity serverEntity;

        TrackedEntity(net.minecraft.world.entity.Entity entity) {
            this.entity = entity;
            this.seenBy = new SeenBy(entity);
            this.serverEntity = org.domi.furnace.compat.nms.NmsServerEntity.of(level, entity, this, seenBy);
        }

        /** 바닐라: 보는 사람 모두에게. */
        public void sendToTrackingPlayers(net.minecraft.network.protocol.Packet<? super net.minecraft.network.protocol.game.ClientGamePacketListener> packet) { send(entity, packet, false); }

        /** 바닐라: 보는 사람과, 엔티티가 플레이어면 자기 자신에게도. */
        public void sendToTrackingPlayersAndSelf(net.minecraft.network.protocol.Packet<? super net.minecraft.network.protocol.game.ClientGamePacketListener> packet) { send(entity, packet, true); }

        /** 바닐라: 보는 사람 가운데 조건에 맞는 이에게. */
        public void sendToTrackingPlayersFiltered(net.minecraft.network.protocol.Packet<? super net.minecraft.network.protocol.game.ClientGamePacketListener> packet,
                                                  java.util.function.Predicate<ServerPlayer> filter) {
            for (var c : seenBy) {
                if (c instanceof net.minecraft.server.network.ServerGamePacketListenerImpl l && filter.test(l.player)) l.send(packet);
            }
        }

        /** 바닐라 updatePlayer: 그 플레이어에 대해 보임을 지금 다시 정한다(보이면 스폰 묶음, 안 보이면 지움). 엔티티를 가진 스레드에서 돈다. */
        public void updatePlayer(ServerPlayer player) {
            edit(player, org.domi.furnace.api.internal.Internals.TRACKER_UPDATE, "ChunkMap$TrackedEntity#updatePlayer");
        }

        /** 바닐라 updatePlayers. */
        public void updatePlayers(List<ServerPlayer> players) {
            for (ServerPlayer p : players) updatePlayer(p);
        }

        /** 바닐라 removePlayer: 보는 사람이면 빼고 그 플레이어에게 지운다. */
        public void removePlayer(ServerPlayer player) {
            edit(player, org.domi.furnace.api.internal.Internals.TRACKER_REMOVE, "ChunkMap$TrackedEntity#removePlayer");
        }

        /** 바닐라 broadcastRemoved: 보는 사람 모두에게 지운다(보는 사람 목록은 그대로 — 다시 보이게 하지 않는다). */
        public void broadcastRemoved() {
            edit(null, org.domi.furnace.api.internal.Internals.TRACKER_REMOVED_ALL, "ChunkMap$TrackedEntity#broadcastRemoved");
        }

        /** Paper(모스라이즈) clearPlayers: 보는 사람 모두를 removePlayer. */
        public final void moonrise$clearPlayers() {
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

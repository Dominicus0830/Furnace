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

    /** Paper: 월드의 서버 시야 거리(2~32로 맞춘 값) — {@code ServerChunkCache#setViewDistance} 가 바꾸면 따라 바뀐다. */
    public int serverViewDistance;

    /**
     * 바닐라(Paper 가 공개) 생성 문맥: 이 레벨의 청크를 만드는 생성기·구조물 템플릿·빛 엔진. 플러그인이 리플렉션으로 이 칸을 바꿔 생성기를 갈아 끼우면
     * (Terra) 호환 계층이 WorldInitEvent 뒤에 알아보고 서버 생성 단계에 잇는다(NmsGeneratorSwap). 주 스레드 우편함은 받지 않는다(부르면 UnsupportedNmsCall).
     */
    public final net.minecraft.world.level.chunk.status.WorldGenContext worldGenContext;
    /** Furnace: 레벨을 만들 때의 생성기(바꿔 끼우기 전) — 바꿔 끼운 생성기가 부르는 "원래 생성기". */
    private final net.minecraft.world.level.chunk.ChunkGenerator furnaceNativeGenerator;

    ChunkMap(ServerLevel level, ThreadedLevelLightEngine lightEngine) {
        super(org.domi.furnace.compat.nms.ShimCtor.TAG);
        this.level = level;
        this.serverViewDistance = Math.max(MIN_VIEW_DISTANCE, Math.min(MAX_VIEW_DISTANCE, level.getWorld().getViewDistance()));
        this.furnaceNativeGenerator = net.minecraft.world.level.chunk.ChunkGenerator.of(level.getWorld().furnaceHandle());
        this.worldGenContext = new net.minecraft.world.level.chunk.status.WorldGenContext(level, furnaceNativeGenerator,
                level.getStructureManager(), lightEngine, org.domi.furnace.compat.nms.NmsGeneratorSwap.MAIN_THREAD_MAILBOX);
    }

    /** 바닐라 generator: 생성 문맥의 생성기(바꿔 끼웠으면 그 생성기 — Paper ServerChunkCache#getGenerator 와 같다). */
    protected net.minecraft.world.level.chunk.ChunkGenerator generator() { return worldGenContext.generator(); }

    /** 호환 모듈 전용: 레벨을 만들 때의 생성기(바꿔 끼우기 전). */
    public net.minecraft.world.level.chunk.ChunkGenerator furnaceNativeGenerator() { return furnaceNativeGenerator; }

    /** 로드된 청크의 자리(바닐라: 보이는 청크 자리 표). 아니면 null. 아무 스레드. */
    public ChunkHolder getVisibleChunkIfPresent(long pos) {
        int x = ChunkPos.getX(pos), z = ChunkPos.getZ(pos);
        return level.getChunkSource().hasChunk(x, z) ? new ChunkHolder(level, new ChunkPos(x, z)) : null;
    }

    /** {@link #getVisibleChunkIfPresent} 와 같다(Furnace 는 갱신 중 자리 표를 따로 두지 않는다). */
    public ChunkHolder getUpdatingChunkIfPresent(long pos) { return getVisibleChunkIfPresent(pos); }

    /**
     * 그 청크를 받고 있는 플레이어. Furnace 는 플레이어마다 받은 청크 목록을 내주지 않아, 그 월드에서 청크까지의 체비셰프 거리가 그 플레이어의 시야 거리
     * 이하인 플레이어로 본다(가정 — 바닐라는 원형 시야 + 실제로 보낸 청크만). onlyOnWatchDistanceEdge 면 거리가 시야 거리와 같은 플레이어만.
     */
    public List<ServerPlayer> getPlayers(ChunkPos pos, boolean onlyOnWatchDistanceEdge) {
        List<ServerPlayer> out = new ArrayList<>();
        for (var p : level.getWorld().getPlayers()) {
            var loc = p.getLocation();
            int d = Math.max(Math.abs((loc.getBlockX() >> 4) - pos.x), Math.abs((loc.getBlockZ() >> 4) - pos.z));
            int view = p.getViewDistance();
            if (onlyOnWatchDistanceEdge ? d == view : d <= view) out.add(((org.bukkit.craftbukkit.entity.CraftPlayer) p).getHandle());
        }
        return out;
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
        for (java.util.UUID id : org.domi.furnace.api.internal.Internals.get().trackingPlayers(handle)) {
            ServerPlayer p = players.getPlayer(id);
            if (p != null) p.connection.send(packet);
        }
        if (andSelf && entity instanceof ServerPlayer self) self.connection.send(packet);
    }
}

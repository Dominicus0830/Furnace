package net.minecraft.server.level;

import io.papermc.paper.chunk.system.scheduling.NewChunkHolder;
import com.mojang.datafixers.util.Either;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * 청크 자리 하나(Mojang 이름 shim, N2b-6): {@code ChunkMap#getVisibleChunkIfPresent} 가 준다. Furnace 는 청크 자리 객체를 따로 두지 않으므로
 * 부를 때마다 서버 청크를 본다 — 로드돼 있으면 그 청크 보기({@link LevelChunk}), 아니면 {@link #UNLOADED_LEVEL_CHUNK}.
 * Furnace 의 로드된 청크는 늘 다 만든 청크이고 서버가 틱 등급을 알려 주지 않으므로, 틱·엔티티 틱 미래도 로드된 청크를 준다 —
 * <b>Paper 와 다른 점</b>: Paper 는 청크가 그 틱 등급에 못 미치면 아직 안 끝난 미래를 준다(문서 compat-nms-n2b6 "Paper 와 다른 점").
 */
class ChunkHolder {

    public static final Either<ChunkAccess, ChunkLoadingFailure> UNLOADED_CHUNK = Either.right(ChunkLoadingFailure.UNLOADED);
    public static final CompletableFuture<Either<ChunkAccess, ChunkLoadingFailure>> UNLOADED_CHUNK_FUTURE = CompletableFuture.completedFuture(UNLOADED_CHUNK);
    public static final Either<LevelChunk, ChunkLoadingFailure> UNLOADED_LEVEL_CHUNK = Either.right(ChunkLoadingFailure.UNLOADED);
    private static final CompletableFuture<Either<LevelChunk, ChunkLoadingFailure>> UNLOADED_LEVEL_CHUNK_FUTURE = CompletableFuture.completedFuture(UNLOADED_LEVEL_CHUNK);

    private final ServerLevel level;
    /** Paper(공개): 이 자리의 청크 좌표. */
    public final ChunkPos pos;
    /** Paper 필드: 이 청크를 받는 플레이어를 찾아 주는 쪽(바닐라는 청크 지도). Furnace 도 그 월드의 청크 지도다. */
    public final PlayerProvider playerProvider;

    /** Paper 청크 체계 쪽 자리. */
    public final NewChunkHolder newChunkHolder;

    private ChunkHolder(ServerLevel level, ChunkPos pos, NewChunkHolder newChunkHolder) {
        this.pos = pos;
        this.level = level;
        this.playerProvider = level.getChunkSource().chunkMap;
        this.newChunkHolder = newChunkHolder;
    }

    /** 호환 모듈 전용({@link NewChunkHolder} 가 자기 짝으로 만든다). */
    public static ChunkHolder furnaceFor(ServerLevel level, ChunkPos pos, NewChunkHolder newChunkHolder) { return new ChunkHolder(level, pos, newChunkHolder); }

    /** 호환 모듈 전용: 이 자리가 속한 청크 지도. */
    public ChunkMap furnaceChunkMap() { return level.getChunkSource().chunkMap; }

    // ------------------------------------------------------------------ 이 청크를 받는 플레이어(서버의 접속마다 보낸 청크 목록)

    /** Paper: 이 청크를 받은 플레이어. onlyOnWatchDistanceEdge 면 옆 청크 가운데 아직 안 받은 것이 있는 플레이어만. */
    public List<ServerPlayer> getPlayers(boolean onlyOnWatchDistanceEdge) { return level.getChunkSource().chunkMap.getPlayers(pos, onlyOnWatchDistanceEdge); }

    /** Paper: 청크를 보낸 쪽이 받은 플레이어를 적는다. Furnace 는 서버의 접속이 보낸 청크를 스스로 적으므로, 보내지 않은 것을 보냈다고 적을 수 없다. */
    public void addPlayer(ServerPlayer player) {
        if (hasChunkBeenSent(player)) throw new IllegalStateException("Already sent chunk " + pos + " in world '" + level.getWorld().getName() + "' to player " + player);
        throw new UnsupportedOperationException("the server records sent chunks itself (chunk " + pos + ")");
    }

    /** {@link #addPlayer} 의 반대 — 같은 까닭으로 서버만 지운다. */
    public void removePlayer(ServerPlayer player) {
        if (!hasChunkBeenSent(player)) throw new IllegalStateException("Have not sent chunk " + pos + " in world '" + level.getWorld().getName() + "' to player " + player);
        throw new UnsupportedOperationException("the server records sent chunks itself (chunk " + pos + ")");
    }

    /** 바닐라: 그 구역의 빛을 이번 틱 끝에 보는 사람들에게 다시 보낸다. 다른 스레드에서 부르면 그 청크의 region 에 맡긴다. */
    public void sectionLightChanged(net.minecraft.world.level.LightLayer lightType, int y) {
        var w = level.getWorld().furnaceHandle();
        org.domi.furnace.compat.nms.NmsOwner.call(w, pos.getMinBlockX(), org.domi.furnace.compat.nms.NmsOwner.CHUNK_LEVEL, pos.getMinBlockZ(), "ChunkHolder#sectionLightChanged",
                () -> org.domi.furnace.compat.nms.NmsChunks.bridge().markLightChangedNow(w, pos.x, y, pos.z, lightType == net.minecraft.world.level.LightLayer.SKY));
    }

    public boolean hasChunkBeenSent() { return !getPlayers(false).isEmpty(); }

    private boolean hasChunkBeenSent(ServerPlayer to) { return level.getChunkSource().chunkMap.furnaceTracked(to, pos.x, pos.z); }

    // ------------------------------------------------------------------ 바뀐 것 알리기

    /** 바닐라: 그 블록이 바뀌었다고 적어 둔다(틱 끝에 보낸다) — 서버의 같은 길({@link ServerChunkCache#blockChanged}). */
    public void blockChanged(net.minecraft.core.BlockPos pos) { level.getChunkSource().blockChanged(pos); }

    /** Paper: 적어 둔 블록·빛 변경이 있는가(이번 틱 끝에 보낼 것). 그 청크를 가진 스레드에서 본다. 로드돼 있지 않으면 거짓. */
    public final boolean needsBroadcastChanges() {
        var w = level.getWorld().furnaceHandle();
        if (!org.domi.furnace.compat.nms.NmsChunks.bridge().isLoaded(w, pos.x, pos.z)) return false;
        return org.domi.furnace.compat.nms.NmsOwner.call(w, pos.getMinBlockX(), org.domi.furnace.compat.nms.NmsOwner.CHUNK_LEVEL, pos.getMinBlockZ(), "ChunkHolder#needsBroadcastChanges",
                () -> org.domi.furnace.compat.nms.NmsChunks.bridge().pendingChangesNow(w, pos.x, pos.z));
    }

    /** 바닐라: 적어 둔 변경을 이 청크를 받는 플레이어에게 보낸다. 서버가 틱마다 스스로 보내므로 할 일이 없다. */
    public void broadcastChanges(LevelChunk chunk) {}

    /** 바닐라 ChunkHolder#getLastAvailable: 지금 가장 최근 단계의 청크. Furnace 는 로드된 청크가 늘 다 만든 청크라 {@link #getFullChunkNow()} 와 같다(없으면 null). */
    public net.minecraft.world.level.chunk.ChunkAccess getLastAvailable() { return getFullChunkNow(); }

    public LevelChunk getFullChunkNow() { return level.getChunkSource().getChunkNow(pos.x, pos.z); }

    public LevelChunk getFullChunkNowUnchecked() { return getFullChunkNow(); }

    /**
     * 바닐라 ChunkHolder.getFullStatus: 로드된 청크면 그 단계({@link LevelChunk#getFullStatus} 와 같은 규칙), 아니면 INACCESSIBLE(아무 스레드 — 주인을 찾기 전에 본다).
     * 바닐라는 홀더의 레벨이라 다 불러오기 전에도 FULL 일 수 있다 — Furnace 는 로드가 끝난 청크만 단계를 준다(T-204 설계 9장 가정).
     */
    public FullChunkStatus getFullStatus() { return furnaceFullStatus(); }

    /** 호환 모듈 전용: {@link #getFullStatus} 의 몸통. */
    public FullChunkStatus furnaceFullStatus() {
        var w = level.getWorld().furnaceHandle();
        if (!org.domi.furnace.compat.nms.NmsChunks.bridge().isLoaded(w, pos.x, pos.z)) return FullChunkStatus.INACCESSIBLE;
        int s = org.domi.furnace.compat.nms.NmsOwner.call(w, pos.getMinBlockX(), org.domi.furnace.compat.nms.NmsOwner.CHUNK_LEVEL, pos.getMinBlockZ(), "ChunkHolder#getFullStatus",
                () -> org.domi.furnace.compat.nms.NmsChunks.bridge().fullChunkStatusNow(w, pos.x, pos.z));
        return FullChunkStatus.furnaceOf(s);
    }

    private CompletableFuture<Either<LevelChunk, ChunkLoadingFailure>> loadedFuture() {
        LevelChunk c = getFullChunkNow();
        return c == null ? UNLOADED_LEVEL_CHUNK_FUTURE : CompletableFuture.completedFuture(Either.left(c));
    }

    public CompletableFuture<Either<LevelChunk, ChunkLoadingFailure>> getTickingChunkFuture() { return loadedFuture(); }

    public CompletableFuture<Either<LevelChunk, ChunkLoadingFailure>> getEntityTickingChunkFuture() { return loadedFuture(); }

    public CompletableFuture<Either<LevelChunk, ChunkLoadingFailure>> getFullChunkFuture() { return loadedFuture(); }

    public final LevelChunk getTickingChunk() { return getFullChunkNow(); }

    public final LevelChunk getSendingChunk() { return getFullChunkNow(); }

    public final LevelChunk getFullChunk() { return getFullChunkNow(); }

    public final ChunkPos getPos() { return pos; }

    /** 바닐라: 청크를 못 얻은 까닭. */
    public interface ChunkLoadingFailure {
        ChunkLoadingFailure UNLOADED = new ChunkLoadingFailure() {
            @Override
            public String toString() { return "UNLOADED"; }
        };
    }

    @Override
    public String toString() { return "ChunkHolder[" + level.getWorld().getName() + " " + pos + "]"; }
}

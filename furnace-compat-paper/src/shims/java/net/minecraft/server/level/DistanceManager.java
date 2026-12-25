package net.minecraft.server.level;

import ca.spottedleaf.moonrise.patches.chunk_system.scheduling.ChunkHolderManager;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;

/**
 * 청크 거리(티켓) 관리자(Mojang 이름 shim, 2026-12-22). Paper(Moonrise)처럼 티켓은 레벨의 {@link ChunkHolderManager} 가 맡고(Furnace 청크 티켓으로 옮긴다), 플레이어 둘레의
 * 자연 스폰 청크는 서버가 접속 중인 플레이어로 센다. 그래서 플레이어를 넣고 빼는 메서드는 접속 중인 플레이어면 할 일이 없고, 접속하지 않은 플레이어 객체는
 * 스폰 둘레에 넣을 길이 없어 거절한다.
 */
class DistanceManager {

    /** 바닐라 자연 스폰 둘레(청크). */
    private static final int SPAWN_RADIUS = 8;

    protected DistanceManager(java.util.concurrent.Executor workerExecutor, java.util.concurrent.Executor mainThreadExecutor) {}

    public abstract ChunkMap moonrise$getChunkMap();

    protected abstract boolean isChunkToRemove(long pos);

    protected abstract ChunkHolder getChunk(long pos);

    protected abstract ChunkHolder updateChunkScheduling(long pos, int level, ChunkHolder holder, int oldLevel);

    public final ChunkHolderManager moonrise$getChunkHolderManager() { return moonrise$getChunkMap().level.furnaceChunkScheduler().chunkHolderManager; }

    // ------------------------------------------------------------------ 플레이어 둘레

    private ServerPlayer own(ServerPlayer player, String what) {
        if (!moonrise$getChunkMap().level.players().contains(player)) {
            throw new UnsupportedNmsCall(what, "the server tracks the players that are in the level by itself; this player is not in " + moonrise$getChunkMap().level.getWorld().getName());
        }
        return player;
    }

    public final void moonrise$addPlayer(ServerPlayer player, SectionPos pos) { own(player, "DistanceManager#moonrise$addPlayer"); }

    /** 나간 플레이어는 서버가 이미 뺐다. */
    public final void moonrise$removePlayer(ServerPlayer player, SectionPos pos) {}

    public final void moonrise$updatePlayer(ServerPlayer player, SectionPos oldPos, SectionPos newPos, boolean oldIgnore, boolean newIgnore) {
        if (!newIgnore) own(player, "DistanceManager#moonrise$updatePlayer");
    }

    public void addPlayer(SectionPos pos, ServerPlayer player) { own(player, "DistanceManager#addPlayer"); }

    public void removePlayer(SectionPos pos, ServerPlayer player) {}

    /** 자연 스폰을 만드는 플레이어의 청크들. 바닐라: 관전자는 게임 규칙 spectatorsGenerateChunks 가 켜져 있을 때만. */
    private Set<ChunkPos> spawnCenters() {
        ServerLevel level = moonrise$getChunkMap().level;
        boolean spectators = level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_SPECTATORSGENERATECHUNKS);
        Set<ChunkPos> out = new HashSet<>();
        for (ServerPlayer p : level.players()) if (spectators || !p.isSpectator()) out.add(p.chunkPosition());
        return out;
    }

    /** 바닐라: 플레이어에게서 8 청크 안(정사각형)인 청크의 수 — 자연 스폰 상한의 바탕. */
    public int getNaturalSpawnChunkCount() {
        it.unimi.dsi.fastutil.longs.LongOpenHashSet near = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
        for (ChunkPos c : spawnCenters()) {
            for (int dx = -SPAWN_RADIUS; dx <= SPAWN_RADIUS; dx++) for (int dz = -SPAWN_RADIUS; dz <= SPAWN_RADIUS; dz++) near.add(ChunkPos.asLong(c.x + dx, c.z + dz));
        }
        return near.size();
    }

    public boolean hasPlayersNearby(long chunkPos) {
        int x = ChunkPos.getX(chunkPos), z = ChunkPos.getZ(chunkPos);
        for (ChunkPos c : spawnCenters()) if (Math.abs(c.x - x) <= SPAWN_RADIUS && Math.abs(c.z - z) <= SPAWN_RADIUS) return true;
        return false;
    }

    // ------------------------------------------------------------------ 거리 설정

    /** 바닐라: 서버 시야 거리. */
    protected void updatePlayerTickets(int viewDistance) { moonrise$getChunkMap().setServerViewDistance(viewDistance); }

    public void updateSimulationDistance(int simulationDistance) { moonrise$getChunkMap().level.getChunkSource().setSimulationDistance(simulationDistance); }
}

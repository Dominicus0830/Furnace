package co.aikar.timings;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * Paper 월드마다의 시간 측정 칸(2026-12-23). {@link MinecraftTimings} 와 같이 시간 측정은 늘 꺼진 상태라(Paper 기본값 {@code timings.enabled=false}) 모든 칸이
 * 아무 일도 하지 않는 Timing 이다.
 */
public class WorldTimingsHandler {

    public final Timing poiUnload = NullTimingHandler.NULL;
    public final Timing chunkUnload = NullTimingHandler.NULL;
    public final Timing poiSaveDataSerialization = NullTimingHandler.NULL;
    public final Timing chunkSave = NullTimingHandler.NULL;
    public final Timing chunkSaveDataSerialization = NullTimingHandler.NULL;
    public final Timing chunkSaveIOWait = NullTimingHandler.NULL;
    public final Timing chunkUnloadPrepareSave = NullTimingHandler.NULL;
    public final Timing chunkUnloadPOISerialization = NullTimingHandler.NULL;
    public final Timing chunkUnloadDataSave = NullTimingHandler.NULL;
    public final Timing mobSpawn = NullTimingHandler.NULL;
    public final Timing doChunkUnload = NullTimingHandler.NULL;
    public final Timing doPortalForcer = NullTimingHandler.NULL;
    public final Timing scheduledBlocks = NullTimingHandler.NULL;
    public final Timing scheduledBlocksCleanup = NullTimingHandler.NULL;
    public final Timing scheduledBlocksTicking = NullTimingHandler.NULL;
    public final Timing chunkTicks = NullTimingHandler.NULL;
    public final Timing lightChunk = NullTimingHandler.NULL;
    public final Timing chunkTicksBlocks = NullTimingHandler.NULL;
    public final Timing doVillages = NullTimingHandler.NULL;
    public final Timing doChunkMap = NullTimingHandler.NULL;
    public final Timing doChunkMapUpdate = NullTimingHandler.NULL;
    public final Timing doChunkMapToUpdate = NullTimingHandler.NULL;
    public final Timing doChunkMapSortMissing = NullTimingHandler.NULL;
    public final Timing doChunkMapSortSendToPlayers = NullTimingHandler.NULL;
    public final Timing doChunkMapPlayersNeedingChunks = NullTimingHandler.NULL;
    public final Timing doChunkMapPendingSendToPlayers = NullTimingHandler.NULL;
    public final Timing doChunkMapUnloadChunks = NullTimingHandler.NULL;
    public final Timing doChunkGC = NullTimingHandler.NULL;
    public final Timing doSounds = NullTimingHandler.NULL;
    public final Timing entityRemoval = NullTimingHandler.NULL;
    public final Timing entityTick = NullTimingHandler.NULL;
    public final Timing tileEntityTick = NullTimingHandler.NULL;
    public final Timing tileEntityPending = NullTimingHandler.NULL;
    public final Timing tracker1 = NullTimingHandler.NULL;
    public final Timing tracker2 = NullTimingHandler.NULL;
    public final Timing doTick = NullTimingHandler.NULL;
    public final Timing tickEntities = NullTimingHandler.NULL;
    public final Timing chunks = NullTimingHandler.NULL;
    public final Timing newEntities = NullTimingHandler.NULL;
    public final Timing raids = NullTimingHandler.NULL;
    public final Timing chunkProviderTick = NullTimingHandler.NULL;
    public final Timing broadcastChunkUpdates = NullTimingHandler.NULL;
    public final Timing countNaturalMobs = NullTimingHandler.NULL;
    public final Timing chunkLoad = NullTimingHandler.NULL;
    public final Timing chunkLoadPopulate = NullTimingHandler.NULL;
    public final Timing syncChunkLoad = NullTimingHandler.NULL;
    public final Timing chunkLoadLevelTimer = NullTimingHandler.NULL;
    public final Timing chunkIO = NullTimingHandler.NULL;
    public final Timing chunkPostLoad = NullTimingHandler.NULL;
    public final Timing worldSave = NullTimingHandler.NULL;
    public final Timing worldSaveChunks = NullTimingHandler.NULL;
    public final Timing worldSaveLevel = NullTimingHandler.NULL;
    public final Timing chunkSaveData = NullTimingHandler.NULL;
    public final Timing miscMobSpawning = NullTimingHandler.NULL;

    public WorldTimingsHandler(Level server) {}

    /** Paper: 예약 틱 목록마다의 칸. */
    public static Timing getTickList(ServerLevel worldserver, String timingsType) { return NullTimingHandler.NULL; }
}

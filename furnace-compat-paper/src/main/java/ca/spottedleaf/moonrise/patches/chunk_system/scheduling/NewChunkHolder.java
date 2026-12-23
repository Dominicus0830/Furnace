package ca.spottedleaf.moonrise.patches.chunk_system.scheduling;

import ca.spottedleaf.concurrentutil.executor.standard.PrioritisedExecutor;
import ca.spottedleaf.moonrise.patches.chunk_system.level.poi.PoiChunk;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * Paper(Moonrise) 청크 자리 하나의 보기(2026-12-22): 올라와 있는 청크마다 물을 때 만든다. 값은 부를 때의 서버 청크에서 읽으므로 청크가 내려가면 INACCESSIBLE·null 이 된다.
 * Furnace 에 올라온 청크는 늘 다 만든 청크라 생성 중 단계·생성 작업·이웃 대기 칸은 없다. 같은 자리의 보기 둘은 같다(equals).
 */
public final class NewChunkHolder {

    public final ServerLevel world;
    public final int chunkX;
    public final int chunkZ;
    public final ChunkTaskScheduler scheduler;
    /** 바닐라 쪽 자리(이 자리를 쥔다). */
    public final ChunkHolder vanillaChunkHolder;

    NewChunkHolder(ServerLevel world, int chunkX, int chunkZ, ChunkTaskScheduler scheduler) {
        this.world = world;
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.scheduler = scheduler;
        this.vanillaChunkHolder = ChunkHolder.furnaceFor(world, new net.minecraft.world.level.ChunkPos(chunkX, chunkZ), this);
    }

    /** Paper: 청크와 그 단계 한 쌍. */
    public record ChunkCompletion(ChunkAccess chunk, ChunkStatus genStatus) {}

    public ChunkAccess getCurrentChunk() { return world.getChunkSource().getChunkNow(chunkX, chunkZ); }

    public ChunkCompletion getLastChunkCompletion() {
        ChunkAccess c = getCurrentChunk();
        return c == null ? null : new ChunkCompletion(c, ChunkStatus.FULL);
    }

    /** 올라온 청크는 다 만든 것이라 어느 단계로 물어도 그 청크다. */
    public ChunkAccess getChunkIfPresentUnchecked(ChunkStatus status) { return getCurrentChunk(); }

    public ChunkAccess getChunkIfPresent(ChunkStatus status) { return getCurrentChunk(); }

    public ChunkStatus getCurrentGenStatus() { return getCurrentChunk() == null ? null : ChunkStatus.FULL; }

    public ChunkStatus getRequestedGenStatus() { return null; }

    public boolean hasGenerationTask() { return false; }

    public boolean hasFailedGeneration() { return false; }

    public FullChunkStatus getChunkStatus() { return vanillaChunkHolder.furnaceFullStatus(); }

    /** 단계에 맞는 바닐라 티켓 수준(다 불러옴 33, 블록 틱 32, 엔티티 틱 31). 서버는 티켓 수준을 두지 않아 더 낮은 값은 나오지 않는다. */
    public int getTicketLevel() { return ChunkLevel.byStatus(getChunkStatus()); }

    public boolean isFullChunkReady() { return getChunkStatus().isOrAfter(FullChunkStatus.FULL); }

    public boolean isTickingReady() { return getChunkStatus().isOrAfter(FullChunkStatus.BLOCK_TICKING); }

    public boolean isEntityTickingReady() { return getChunkStatus().isOrAfter(FullChunkStatus.ENTITY_TICKING); }

    public boolean isNeighbourFullLoaded(int relativeX, int relativeZ) { return world.getChunkSource().hasChunk(chunkX + relativeX, chunkZ + relativeZ); }

    /** 서버는 엔티티·관심 지점을 청크와 함께 올린다. */
    public boolean isPoiChunkLoaded() { return world.getChunkSource().hasChunk(chunkX, chunkZ); }

    public PoiChunk getPoiChunk() { return scheduler.chunkHolderManager.getPoiChunkIfLoaded(chunkX, chunkZ, false); }

    public void raisePriority(PrioritisedExecutor.Priority priority) { scheduler.raisePriority(chunkX, chunkZ, priority); }

    public void setPriority(PrioritisedExecutor.Priority priority) { scheduler.setPriority(chunkX, chunkZ, priority); }

    public void lowerPriority(PrioritisedExecutor.Priority priority) { scheduler.lowerPriority(chunkX, chunkZ, priority); }

    @Override
    public boolean equals(Object o) { return o instanceof NewChunkHolder h && h.world == world && h.chunkX == chunkX && h.chunkZ == chunkZ; }

    @Override
    public int hashCode() { return 31 * chunkX + chunkZ; }

    @Override
    public String toString() { return "NewChunkHolder{world=" + world.getWorld().getName() + ", chunkX=" + chunkX + ", chunkZ=" + chunkZ + ", status=" + getChunkStatus() + "}"; }
}

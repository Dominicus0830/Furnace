package io.papermc.paper.chunk.system.scheduling;

import ca.spottedleaf.concurrentutil.executor.standard.PrioritisedExecutor;
import io.papermc.paper.chunk.system.poi.PoiChunk;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;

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

    public ChunkStatus getCurrentGenStatus() { return getCurrentChunk() == null ? null : ChunkStatus.FULL; }

    public ChunkStatus getRequestedGenStatus() { return null; }

    public boolean hasGenerationTask() { return false; }

    public boolean hasFailedGeneration() { return false; }

    public FullChunkStatus getChunkStatus() { return vanillaChunkHolder.furnaceFullStatus(); }

    /** 단계에 맞는 바닐라 티켓 수준(다 불러옴 33, 블록 틱 32, 엔티티 틱 31). 서버는 티켓 수준을 두지 않아 더 낮은 값은 나오지 않는다. */
    public int getTicketLevel() { return ChunkLevel.byStatus(getChunkStatus()); }

    private static final FullChunkStatus[] CHUNK_STATUS_BY_ID = FullChunkStatus.values();

    /** Paper 가 단계 둘을 묶어 둔 값에서 지금 단계(아래 32비트)와 가고 있는 단계(위 32비트). */
    public static FullChunkStatus getCurrentChunkStatus(long encoded) { return CHUNK_STATUS_BY_ID[(int) encoded]; }

    public static FullChunkStatus getPendingChunkStatus(long encoded) { return CHUNK_STATUS_BY_ID[(int) (encoded >>> 32)]; }

    /** 올라와 있는 청크의 엔티티 묶음, 아니면 null. */
    public io.papermc.paper.world.ChunkEntitySlices getEntityChunk() {
        return world.getChunkSource().hasChunk(chunkX, chunkZ) ? io.papermc.paper.world.ChunkEntitySlices.furnaceOf(world, chunkX, chunkZ) : null;
    }

    /** 서버는 엔티티를 청크와 함께 바로 올려, 읽어 두고 아직 안 올린 저장 값이 없다. */
    public boolean isEntityChunkNBTLoaded() { return false; }

    /** 엔티티·관심 지점만 따로 불러오는 일은 없다(청크와 함께 온다). */
    public ChunkLoadTask.EntityDataLoadTask getEntityDataLoadTask() { return null; }

    public ChunkLoadTask.PoiDataLoadTask getPoiDataLoadTask() { return null; }

    /** 다른 청크가 급하다고 부탁하지 않은 청크의 우선순위. */
    public PrioritisedExecutor.Priority getEffectivePriority() { return PrioritisedExecutor.Priority.NORMAL; }

    /** 이웃 청크를 만들 때 넘기는 꼴(다 만든 청크는 고칠 수 없는 껍질로 싼다). */
    public ChunkAccess getChunkForNeighbourAccess() {
        ChunkAccess c = getCurrentChunk();
        return c instanceof net.minecraft.world.level.chunk.LevelChunk full ? new net.minecraft.world.level.chunk.ImposterProtoChunk(full, false) : c;
    }

    /** 내려도 되면 null, 아니면 막는 까닭(Paper 와 같은 낱말). 서버가 쥔 청크는 티켓 수준이 있다. */
    public String isSafeToUnload() { return getChunkStatus() == FullChunkStatus.INACCESSIBLE ? null : "ticket_level"; }

    /** Paper {@code /paper debug chunks} 의 한 칸. 서버에 없는 값(생성 작업·이웃 대기)은 비어 있다. */
    public com.google.gson.JsonObject getDebugJson() {
        com.google.gson.JsonObject out = new com.google.gson.JsonObject();
        ChunkCompletion last = getLastChunkCompletion();
        boolean loaded = isPoiChunkLoaded();
        FullChunkStatus status = getChunkStatus();
        out.addProperty("chunkX", chunkX);
        out.addProperty("chunkZ", chunkZ);
        out.addProperty("entity_chunk", loaded ? "transient=false" : "null");
        out.addProperty("poi_chunk", "null=" + !loaded);
        out.addProperty("completed_chunk_class", last == null ? "null" : last.chunk().getClass().getName());
        out.addProperty("completed_gen_status", last == null ? "null" : last.genStatus().toString());
        out.addProperty("priority", String.valueOf(getEffectivePriority()));
        out.addProperty("neighbour_requested_priority", "null");
        out.addProperty("generation_task", "null");
        out.addProperty("is_safe_unload", String.valueOf(isSafeToUnload()));
        out.addProperty("old_ticket_level", getTicketLevel());
        out.addProperty("current_ticket_level", getTicketLevel());
        out.addProperty("neighbours_using_chunk", 0);
        com.google.gson.JsonObject neighbours = new com.google.gson.JsonObject();
        neighbours.add("blocking_gen_task", new com.google.gson.JsonArray());
        neighbours.add("neighbours_waiting_on_us", new com.google.gson.JsonArray());
        out.add("neighbour_state", neighbours);
        out.addProperty("fullchunkstatus", String.valueOf(status));
        out.addProperty("fullchunkstatus_raw", status.ordinal() | (long) status.ordinal() << 32);
        out.addProperty("requested_generation", "null");
        out.addProperty("has_entity_load_task", false);
        out.addProperty("has_poi_load_task", false);
        for (String unload : new String[] {"entity", "poi", "chunk"}) out.add(unload + "_unload_completable", com.google.gson.JsonNull.INSTANCE);
        out.addProperty("unload_task_priority", "null");
        out.addProperty("unload_task_priority_raw", "null");
        out.addProperty("killed", false);
        return out;
    }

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

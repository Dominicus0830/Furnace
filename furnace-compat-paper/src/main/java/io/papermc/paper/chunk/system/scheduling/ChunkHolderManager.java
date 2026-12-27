package io.papermc.paper.chunk.system.scheduling;

import ca.spottedleaf.concurrentutil.executor.standard.PrioritisedExecutor;
import io.papermc.paper.chunk.system.ChunkSystem;
import io.papermc.paper.chunk.system.poi.PoiChunk;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.Ticket;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.SortedArraySet;
import net.minecraft.world.level.ChunkPos;
import org.bukkit.plugin.Plugin;
import org.domi.furnace.compat.nms.NmsPoiChunks;
import org.domi.furnace.compat.nms.NmsTickets;

/**
 * Paper(Moonrise) 청크 자리 관리자의 레벨마다 하나인 보기(2026-12-22). 자리({@link NewChunkHolder})는 물을 때마다 서버 청크에서 만들고, 티켓은 Furnace 청크 티켓으로
 * 옮긴다({@link NmsTickets} — 거는 플러그인이 주인이다). 청크를 올리고 내리고 저장하는 일은 서버가 스스로 하므로 Paper 가 틱마다 부르는
 * {@link #tick}·{@link #processUnloads}·{@link #autoSave}·{@link #processTicketUpdates()} 는 할 일이 없다.
 *
 * <p>Paper 와 다른 점: 플레이어 시야나 스폰 때문에 올라와 있는 청크에는 여기 보이는 티켓이 없다(서버가 티켓으로 올리지 않는다). 불러오는 중인 자리는 주지 않는다.
 */
public final class ChunkHolderManager {

    private final ServerLevel world;
    private final ChunkTaskScheduler taskScheduler;

    ChunkHolderManager(ServerLevel world, ChunkTaskScheduler taskScheduler) {
        this.world = world;
        this.taskScheduler = taskScheduler;
    }

    // ------------------------------------------------------------------ 자리

    /** 올라와 있는 청크의 자리, 아니면 null. 아무 스레드. */
    public NewChunkHolder getChunkHolder(int chunkX, int chunkZ) {
        return world.getChunkSource().hasChunk(chunkX, chunkZ) ? new NewChunkHolder(world, chunkX, chunkZ, taskScheduler) : null;
    }

    /** 호환 모듈 전용 — 그 청크의 지금 단계(안 올라와 있으면 INACCESSIBLE). */
    public net.minecraft.server.level.FullChunkStatus furnaceStatus(int chunkX, int chunkZ) {
        NewChunkHolder h = getChunkHolder(chunkX, chunkZ);
        return h == null ? net.minecraft.server.level.FullChunkStatus.INACCESSIBLE : h.getChunkStatus();
    }

    public NewChunkHolder getChunkHolder(long position) { return getChunkHolder(ChunkPos.getX(position), ChunkPos.getZ(position)); }

    public List<NewChunkHolder> getChunkHolders() {
        int[] c = world.getWorld().furnaceHandle().loadedChunkCoords();
        List<NewChunkHolder> out = new ArrayList<>(c.length / 2);
        for (int i = 0; i + 1 < c.length; i += 2) out.add(new NewChunkHolder(world, c[i], c[i + 1], taskScheduler));
        return out;
    }

    public List<ChunkHolder> getOldChunkHolders() { return ChunkSystem.getVisibleChunkHolders(world); }

    public int size() { return world.getChunkSource().getLoadedChunksCount(); }

    // ------------------------------------------------------------------ 티켓

    public <T> boolean addTicketAtLevel(TicketType<T> type, ChunkPos pos, int level, T identifier) { return NmsTickets.tryAdd(world, type, pos, level, identifier); }

    public <T> boolean addTicketAtLevel(TicketType<T> type, int chunkX, int chunkZ, int level, T identifier) {
        return addTicketAtLevel(type, new ChunkPos(chunkX, chunkZ), level, identifier);
    }

    public <T> boolean addTicketAtLevel(TicketType<T> type, long chunk, int level, T identifier) { return addTicketAtLevel(type, new ChunkPos(chunk), level, identifier); }

    public <T> boolean removeTicketAtLevel(TicketType<T> type, ChunkPos pos, int level, T identifier) { return NmsTickets.removeFor(world, type, pos, level, identifier); }

    public <T> boolean removeTicketAtLevel(TicketType<T> type, int chunkX, int chunkZ, int level, T identifier) {
        return removeTicketAtLevel(type, new ChunkPos(chunkX, chunkZ), level, identifier);
    }

    public <T> boolean removeTicketAtLevel(TicketType<T> type, long chunk, int level, T identifier) { return removeTicketAtLevel(type, new ChunkPos(chunk), level, identifier); }

    /** Paper: 더하고 나서 뺀다(그 사이 청크가 내려가지 않게). */
    public <T, V> void addAndRemoveTickets(long chunk, TicketType<T> addType, int addLevel, T addIdentifier, TicketType<V> removeType, int removeLevel, V removeIdentifier) {
        addTicketAtLevel(addType, chunk, addLevel, addIdentifier);
        removeTicketAtLevel(removeType, chunk, removeLevel, removeIdentifier);
    }

    /** Paper: 뺄 티켓이 있을 때만 더한다. */
    public <T, V> boolean addIfRemovedTicket(long chunk, TicketType<T> addType, int addLevel, T addIdentifier, TicketType<V> removeType, int removeLevel, V removeIdentifier) {
        ChunkPos pos = new ChunkPos(chunk);
        if (!NmsTickets.has(world, removeType, pos, removeLevel, removeIdentifier)) return false;
        addTicketAtLevel(addType, pos, addLevel, addIdentifier);
        removeTicketAtLevel(removeType, pos, removeLevel, removeIdentifier);
        return true;
    }

    public <T> void removeAllTicketsFor(TicketType<T> ticketType, int ticketLevel, T ticketIdentifier) { NmsTickets.removeAllFor(world, ticketType, ticketLevel, ticketIdentifier); }

    /** Paper 와 같은 문구: 그 청크의 첫 티켓, 없으면 "no_ticket". */
    public String getTicketDebugString(long coordinate) {
        SortedArraySet<Ticket<?>> tickets = getTicketsCopy().get(coordinate);
        return tickets != null && !tickets.isEmpty() ? tickets.first().toString() : "no_ticket";
    }

    /** 이 레벨에 걸린 티켓의 사본(청크 → 티켓들). */
    public Long2ObjectOpenHashMap<SortedArraySet<Ticket<?>>> getTicketsCopy() {
        Long2ObjectOpenHashMap<SortedArraySet<Ticket<?>>> out = new Long2ObjectOpenHashMap<>();
        NmsTickets.forEach(world, (pos, ticket) -> out.computeIfAbsent(pos.toLong(), k -> SortedArraySet.create(4)).add(ticket));
        return out;
    }

    public Collection<Plugin> getPluginChunkTickets(int x, int z) { return world.getWorld().getPluginChunkTickets(x, z); }

    // ------------------------------------------------------------------ 관심 지점

    /** 올라와 있는 청크의 관심 지점(지금 서버 값, 고치면 서버에 옮긴다), 안 올라와 있으면 null. */
    public PoiChunk getPoiChunkIfLoaded(int chunkX, int chunkZ, boolean checkLoadInCallback) { return NmsPoiChunks.loaded(world, chunkX, chunkZ); }

    /** 안 올라온 청크도 저장된 관심 지점을 읽어 준다(청크를 올리지 않는다). */
    public PoiChunk loadPoiChunk(int chunkX, int chunkZ) { return NmsPoiChunks.of(world, chunkX, chunkZ); }

    // ------------------------------------------------------------------ 서버가 스스로 하는 일

    public void tick() {}

    public void processUnloads() {}

    public void autoSave() {}

    /** 티켓은 걸 때 바로 서버로 간다 — 미뤄 둔 변경이 없어 늘 거짓. */
    public boolean processTicketUpdates() { return false; }

    /** 위와 같다(그 청크 둘레만). */
    public boolean processTicketUpdates(int chunkX, int chunkZ) { return false; }

    /** 올라와 있는 청크의 엔티티 묶음. 서버는 엔티티만 따로 올리지 않으므로 청크가 없으면 거절한다. */
    public io.papermc.paper.world.ChunkEntitySlices getOrCreateEntityChunk(int chunkX, int chunkZ, boolean transientChunk) {
        io.papermc.paper.world.ChunkEntitySlices slices = world.getEntityLookup().getChunk(chunkX, chunkZ);
        if (slices != null) return slices;
        throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("ChunkHolderManager#getOrCreateEntityChunk",
                "chunk " + chunkX + ", " + chunkZ + " is not loaded and the server only loads entities together with their chunk (load the chunk first)");
    }

    /** Paper {@code /paper debug chunks} 의 월드 하나. */
    public com.google.gson.JsonObject getDebugJson() {
        com.google.gson.JsonObject out = new com.google.gson.JsonObject();
        out.addProperty("current_tick", org.bukkit.Bukkit.getCurrentTick());
        out.add("unload_queue", new com.google.gson.JsonArray());
        com.google.gson.JsonArray holders = new com.google.gson.JsonArray();
        out.add("chunkholders", holders);
        for (NewChunkHolder h : getChunkHolders()) holders.add(h.getDebugJson());
        return out;
    }

    public com.google.gson.JsonObject getDebugJsonForWatchdog() { return getDebugJson(); }

    public Boolean blockTicketUpdates() { return Boolean.FALSE; }

    public void unblockTicketUpdates(Boolean before) {}

    public void raisePriority(int x, int z, PrioritisedExecutor.Priority priority) { taskScheduler.raisePriority(x, z, priority); }

    public void setPriority(int x, int z, PrioritisedExecutor.Priority priority) { taskScheduler.setPriority(x, z, priority); }

    public void lowerPriority(int x, int z, PrioritisedExecutor.Priority priority) { taskScheduler.lowerPriority(x, z, priority); }

    /** 이 월드를 저장한다(Bukkit {@code World#save} 와 같은 길). 임시 레벨은 저장하지 않는다. */
    public void saveAllChunks(boolean flush, boolean shutdown, boolean logProgress) {
        if (!world.furnaceScratch()) world.getWorld().save();
    }
}

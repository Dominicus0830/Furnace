package ca.spottedleaf.moonrise.patches.chunk_system.scheduling;

import ca.spottedleaf.concurrentutil.executor.standard.PrioritisedExecutor;
import ca.spottedleaf.moonrise.common.util.ChunkSystem;
import ca.spottedleaf.moonrise.patches.chunk_system.level.poi.PoiChunk;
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

    /** Paper 그대로 100틱 뒤 풀리는 티켓 종류(청크를 잠깐 더 붙잡을 때 — FAWE 가 편집할 청크에 건다). */
    public static final TicketType<net.minecraft.util.Unit> UNLOAD_COOLDOWN = TicketType.create("unload_cooldown", (a, b) -> 0, 100);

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

    public NewChunkHolder getChunkHolder(long position) { return getChunkHolder(ChunkPos.getX(position), ChunkPos.getZ(position)); }

    public List<NewChunkHolder> getChunkHolders() {
        int[] c = world.getWorld().furnaceHandle().loadedChunkCoords();
        List<NewChunkHolder> out = new ArrayList<>(c.length / 2);
        for (int i = 0; i + 1 < c.length; i += 2) out.add(new NewChunkHolder(world, c[i], c[i + 1], taskScheduler));
        return out;
    }

    public List<ChunkHolder> getOldChunkHolders() { return ChunkSystem.getVisibleChunkHolders(world); }

    public Iterable<ChunkHolder> getOldChunkHoldersIterable() { return getOldChunkHolders(); }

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
    public PoiChunk loadPoiChunk(int chunkX, int chunkZ) {
        PoiChunk now = NmsPoiChunks.loaded(world, chunkX, chunkZ);
        return now != null ? now : NmsPoiChunks.stored(world, chunkX, chunkZ);
    }

    // ------------------------------------------------------------------ 서버가 스스로 하는 일

    public void tick() {}

    public void processUnloads() {}

    public void autoSave() {}

    /** 티켓은 걸 때 바로 서버로 간다 — 미뤄 둔 변경이 없어 늘 거짓. */
    public boolean processTicketUpdates() { return false; }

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

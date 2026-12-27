package org.bukkit.craftbukkit;

import org.bukkit.Chunk;
import org.bukkit.World;
import org.domi.furnace.compat.paper.Compat;

/**
 * Bukkit Chunk(CraftBukkit 이름 — {@code (CraftChunk) chunk} 캐스트와 {@link #getHandle} 이 된다). 좌표만 들고, 읽을 때마다 서버를 본다.
 */
public final class CraftChunk implements Chunk {

    private final String dimension;
    private final int x, z;
    /** 따로 떨어진 레벨(T-203 임시 월드)의 청크면 그 월드 — 닫힌 뒤에도 getWorld 가 그 월드다(Paper CraftChunk 는 레벨을 쥔다). 보통 월드는 null. */
    private final CraftWorld pinned;

    public CraftChunk(String dimension, int x, int z) {
        this.dimension = dimension;
        this.x = x;
        this.z = z;
        this.pinned = null;
    }

    /** CraftBukkit 생성자: 그 레벨의 청크 자리(임시 월드면 그 월드를 쥔다). */
    public CraftChunk(net.minecraft.server.level.ServerLevel worldServer, int x, int z) {
        this.dimension = worldServer.getWorld().furnaceHandle().dimension();
        this.x = x;
        this.z = z;
        this.pinned = worldServer.furnaceScratch() ? worldServer.getWorld() : null;
    }

    public CraftChunk(net.minecraft.world.level.chunk.LevelChunk chunk) { this(chunk.level, chunk.getPos().x, chunk.getPos().z); }

    /** 호환 모듈 전용: 그 월드를 쥔 청크(임시 월드). */
    public CraftChunk(CraftWorld world, int x, int z) {
        this.dimension = world.furnaceHandle().dimension();
        this.x = x;
        this.z = z;
        this.pinned = world;
    }

    private org.domi.furnace.api.world.World furnace() {
        return pinned != null ? pinned.furnaceHandle() : Compat.furnaceWorld(dimension);
    }

    @Override
    public org.bukkit.ChunkSnapshot getChunkSnapshot() { return getChunkSnapshot(true, false, false); }

    @Override
    public org.bukkit.ChunkSnapshot getChunkSnapshot(boolean includeMaxblocky, boolean includeBiome, boolean includeBiomeTempRain) {
        var cells = org.domi.furnace.compat.CompatInternals.get().chunks().chunkCellsNow(furnace(), x, z);
        if (cells == null) {   // Paper: 안 읽힌 청크는 그 자리에서 올린다
            CraftWorld.checkCanWaitForChunk("snapshot");
            getWorld().loadChunk(x, z, true);
            cells = org.domi.furnace.compat.CompatInternals.get().chunks().chunkCellsNow(furnace(), x, z);
            if (cells == null) throw new IllegalStateException("could not load chunk " + x + ", " + z);
        }
        return new CraftChunkSnapshot(x, z, getWorld().getName(), org.domi.furnace.compat.paper.SnapshotCells.of(cells, true), includeMaxblocky, includeBiome, includeBiomeTempRain,
                getWorld().getFullTime());
    }

    @Override
    public int getX() { return x; }

    @Override
    public int getZ() { return z; }

    @Override
    public org.bukkit.block.Block getBlock(int bx, int by, int bz) {
        com.google.common.base.Preconditions.checkArgument(bx >= 0 && bx <= 15, "x out of range (expected 0-15, got %s)", bx);
        int min = getWorld().getMinHeight(), max = getWorld().getMaxHeight();
        com.google.common.base.Preconditions.checkArgument(by >= min && by <= max, "y out of range (expected %s-%s, got %s)", min, max, by);
        com.google.common.base.Preconditions.checkArgument(bz >= 0 && bz <= 15, "z out of range (expected 0-15, got %s)", bz);
        return getWorld().getBlockAt((x << 4) | bx, by, (z << 4) | bz);
    }

    @Override
    public boolean isForceLoaded() { return getWorld().isChunkForceLoaded(getX(), getZ()); }

    @Override
    public boolean isGenerated() { return getWorld().isChunkGenerated(getX(), getZ()); }

    /** 서버는 청크와 엔티티를 함께 올린다. */
    @Override
    public boolean isEntitiesLoaded() { return isLoaded(); }

    @Override
    public void setForceLoaded(boolean forced) { getWorld().setChunkForceLoaded(getX(), getZ(), forced); }

    @Override
    public boolean addPluginChunkTicket(org.bukkit.plugin.Plugin plugin) { return getWorld().addPluginChunkTicket(getX(), getZ(), plugin); }

    @Override
    public boolean removePluginChunkTicket(org.bukkit.plugin.Plugin plugin) { return getWorld().removePluginChunkTicket(getX(), getZ(), plugin); }

    @Override
    public java.util.Collection<org.bukkit.plugin.Plugin> getPluginChunkTickets() { return getWorld().getPluginChunkTickets(getX(), getZ()); }

    @Override
    public World getWorld() { return pinned != null ? pinned : Compat.world(dimension); }

    @Override
    public boolean isLoaded() { return furnace().isChunkLoaded(x, z); }

    @Override
    public boolean load(boolean generate) { return getWorld().loadChunk(x, z, generate); }

    @Override
    public boolean load() { return load(true); }

    @Override
    public boolean unload(boolean save) { return getWorld().unloadChunk(x, z, save); }

    @Override
    public boolean isSlimeChunk() {
        // 바닐라 WorldgenRandom.seedSlimeChunk(x, z, seed, 솔트).nextInt(10) == 0 (옛 LCG = java.util.Random)
        long seed = getWorld().getSeed();
        long salt = org.domi.furnace.compat.CompatInternals.get().slimeChunkSeed(((CraftWorld) getWorld()).furnaceHandle());
        return new java.util.Random(seed + (long) (x * x * 4987142) + (long) (x * 5947611) + (long) (z * z) * 4392871L + (long) (z * 389711) ^ salt).nextInt(10) == 0;
    }

    @Override
    public long getInhabitedTime() {
        if (!load(true)) return 0L;
        return getHandle(net.minecraft.world.level.chunk.ChunkStatus.FULL).getInhabitedTime();
    }

    @Override
    public void setInhabitedTime(long ticks) {
        if (!load(true)) return;
        org.domi.furnace.compat.nms.NmsOwner.call(furnace(), x << 4, org.domi.furnace.compat.nms.NmsOwner.CHUNK_LEVEL, z << 4,
                "ChunkAccess#setInhabitedTime", () -> org.domi.furnace.compat.nms.NmsChunks.bridge().setInhabitedTimeNow(furnace(), x, z, ticks));
    }

    @Override
    public boolean contains(org.bukkit.block.data.BlockData block) {
        java.util.Objects.requireNonNull(block, "block");
        return org.domi.furnace.compat.nms.NmsOwner.call(furnace(), x << 4, org.domi.furnace.compat.nms.NmsOwner.CHUNK_LEVEL, z << 4,
                "Chunk#contains", () -> getChunkSnapshot(false, false, false).contains(block));
    }

    @Override
    public boolean contains(org.bukkit.block.Biome biome) {
        java.util.Objects.requireNonNull(biome, "biome");
        return org.domi.furnace.compat.nms.NmsOwner.call(furnace(), x << 4, org.domi.furnace.compat.nms.NmsOwner.CHUNK_LEVEL, z << 4,
                "Chunk#contains", () -> getChunkSnapshot(false, true, false).contains(biome));
    }

    @Override
    public boolean unload() { return unload(true); }

    @Override
    public org.bukkit.entity.Entity[] getEntities() {
        var w = furnace();
        if (!w.isChunkLoaded(x, z)) return new org.bukkit.entity.Entity[0];
        java.util.List<org.bukkit.entity.Entity> out = new java.util.ArrayList<>();
        // Paper CraftChunk#getEntities 는 AsyncCatcher 가 없다 — 비동기에서도 읽는다(FAWE 의 엔티티 복사)
        for (var e : org.domi.furnace.compat.nms.NmsChunks.bridge().entitiesInChunkAnyThread(w, x, z)) out.add(Compat.entity(e));
        return out.toArray(new org.bukkit.entity.Entity[0]);
    }

    @Override
    public org.bukkit.block.BlockState[] getTileEntities(boolean useSnapshot) {
        return getTileEntities(block -> true, useSnapshot).toArray(new org.bukkit.block.BlockState[0]);
    }

    @Override
    public java.util.Collection<org.bukkit.block.BlockState> getTileEntities(java.util.function.Predicate<org.bukkit.block.Block> blockPredicate, boolean useSnapshot) {
        java.util.Objects.requireNonNull(blockPredicate, "blockPredicate");
        java.util.List<org.bukkit.block.BlockState> out = new java.util.ArrayList<>();
        var cells = furnace().blockEntityPositionsNow(x, z);
        if (cells.isEmpty()) return out;
        for (var p : cells.get()) {
            org.bukkit.block.Block b = getWorld().getBlockAt(p.x(), p.y(), p.z());
            if (blockPredicate.test(b)) out.add(b.getState(useSnapshot));
        }
        return out;
    }

    private org.bukkit.persistence.PersistentDataContainer pdc;

    @Override
    public org.bukkit.persistence.PersistentDataContainer getPersistentDataContainer() {
        if (pdc == null) pdc = org.domi.furnace.compat.paper.PdcViews.craft(new org.domi.furnace.compat.paper.ChunkPdc(dimension, x, z));
        return pdc;
    }

    public CraftWorld getCraftWorld() { return (CraftWorld) getWorld(); }

    /**
     * Paper CraftChunk.getHandle(status): 그 청크의 NMS 청크(이번 로드 동안 같은 객체). 주인 region 이 아닌 스레드에서는 공개 스냅샷을 읽는 보기이고,
     * 공개본이 아직 없으면 주인이 낼 때까지 기다린다(Paper 가 주 스레드를 기다리는 것과 같은 간선, N2b-3). 옛 주 스레드 코드(전역 빌림 구간)는 주인 region 의
     * 틱이 끝나기를 기다려 빌리고, 안 올라온 청크는 Paper 처럼 그 자리에서 올린다. 다른 region 스레드·구간 밖 전역 스레드는 기다리지 않는다.
     * 그 밖의 스레드에서 로드돼 있지 않으면 IllegalStateException.
     */
    public net.minecraft.world.level.chunk.ChunkAccess getHandle(net.minecraft.world.level.chunk.ChunkStatus status) {
        return getCraftWorld().getHandle().getChunk(x, z, status, true);
    }

    @Override
    public boolean equals(Object o) { return o instanceof CraftChunk c && c.x == x && c.z == z && c.dimension.equals(dimension); }

    @Override
    public int hashCode() { return (x * 31 + z) * 31 + dimension.hashCode(); }

    @Override
    public String toString() { return "CraftChunk{x=" + x + ",z=" + z + "}"; }

    @Override
    public LoadLevel getLoadLevel() { return LoadLevel.valueOf(furnace().chunkLoadLevelNow(x, z).name()); }

    /** Paper {@code getEmptyChunkSnapshot}: {@code World#getEmptyChunkSnapshot} 과 같다. */
    public static org.bukkit.ChunkSnapshot getEmptyChunkSnapshot(int x, int z, CraftWorld world, boolean includeBiome, boolean includeBiomeTempRain) {
        return world.getEmptyChunkSnapshot(x, z, includeBiome, includeBiomeTempRain);
    }
}

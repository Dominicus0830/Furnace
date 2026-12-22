package org.bukkit;

import java.util.Collection;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataHolder;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
/** 청크 좌표 핸들(블록 접근은 H3). */
public interface Chunk extends PersistentDataHolder {

    int getX();

    int getZ();

    World getWorld();

    boolean isLoaded();

    /** Paper: 이 청크의 블록 엔티티(스냅샷). 로드되지 않았으면 빈 배열(Paper 는 불러온다). 이 청크를 가진 region 스레드에서만. */
    /** Paper: 최대 높이 포함 사본(바이옴·빛 없음). */
    default ChunkSnapshot getChunkSnapshot() { return getChunkSnapshot(true, false, false); }

    default ChunkSnapshot getChunkSnapshot(boolean includeMaxblocky, boolean includeBiome, boolean includeBiomeTempRain) {
        return getChunkSnapshot(includeMaxblocky, includeBiome, includeBiomeTempRain, true);
    }

    /** 이 청크의 읽기 전용 사본. 청크가 로드되지 않았으면 UnsupportedFeature(동기로 불러오지 않는다). */
    ChunkSnapshot getChunkSnapshot(boolean includeMaxblocky, boolean includeBiome, boolean includeBiomeTempRain, boolean includeLightData);

    default org.bukkit.block.BlockState[] getTileEntities() { return getTileEntities(true); }

    /** Paper: useSnapshot 이면 사본 상태, 아니면 살아 있는 상태. */
    default org.bukkit.block.BlockState[] getTileEntities(boolean useSnapshot) {
        return getTileEntities(b -> true, useSnapshot).toArray(new org.bukkit.block.BlockState[0]);
    }

    /** Paper: 조건에 맞는 블록 엔티티 상태. */
    Collection<org.bukkit.block.BlockState> getTileEntities(java.util.function.Predicate<? super Block> blockPredicate, boolean useSnapshot);

    /** Paper: /forceload 로 붙잡힌 청크인가. */
    default boolean isForceLoaded() { return getWorld().isChunkForceLoaded(getX(), getZ()); }

    /** Paper: 청크를 붙잡거나 놓는다. */
    default void setForceLoaded(boolean forced) { getWorld().setChunkForceLoaded(getX(), getZ(), forced); }

    /** Paper: 이 청크를 보고 있는 플레이어. */
    default Collection<org.bukkit.entity.Player> getPlayersSeeingChunk() { return getWorld().getPlayersSeeingChunk(this); }

    /** Paper: 슬라임이 나오는 청크인가(월드 시드와 슬라임 시드 987234911 로 정해진다). */
    boolean isSlimeChunk();

    /** Paper: 플레이어가 이 청크 가까이 머문 틱 수. 로드돼 있지 않으면 Paper 처럼 불러온다. */
    long getInhabitedTime();

    /** Paper: 머문 틱 수를 정한다. */
    void setInhabitedTime(long ticks);

    /** Paper: 이 청크에 그 블록 데이터가 하나라도 있는가. */
    boolean contains(BlockData block);

    /** Paper: 이 청크에 그 바이옴이 하나라도 있는가. */
    boolean contains(Biome biome);

    /** Paper: 엔티티가 불러와졌는가(Furnace 는 엔티티가 청크와 함께 로드되므로 isLoaded 와 같다). */
    default boolean isEntitiesLoaded() { return isLoaded(); }

    /** Paper: 이 청크가 이미 생성돼 있는가(저장된 것 포함). */
    default boolean isGenerated() { return getWorld().isChunkGenerated(getX(), getZ()); }

    /** Paper: 이 청크에 플러그인 티켓을 건다(World#addPluginChunkTicket). */
    boolean addPluginChunkTicket(org.bukkit.plugin.Plugin plugin);

    boolean removePluginChunkTicket(org.bukkit.plugin.Plugin plugin);

    java.util.Collection<org.bukkit.plugin.Plugin> getPluginChunkTickets();

    /**
     * 청크 안 좌표(x·z 0..15, y 는 월드 최저..최고 높이 — Paper 처럼 최고 높이도 받는다)의 블록. 범위 밖이면 Paper 와 같은 문구의 IllegalArgumentException.
     * 블록 읽기·쓰기는 Block 의 스레드 규칙을 따른다.
     */
    default org.bukkit.block.Block getBlock(int x, int y, int z) {
        World w = getWorld();
        if (x < 0 || x > 15) throw new IllegalArgumentException("x out of range (expected 0-15, got " + x + ")");
        if (y < w.getMinHeight() || y > w.getMaxHeight()) {
            throw new IllegalArgumentException("y out of range (expected " + w.getMinHeight() + "-" + w.getMaxHeight() + ", got " + y + ")");
        }
        if (z < 0 || z > 15) throw new IllegalArgumentException("z out of range (expected 0-15, got " + z + ")");
        return w.getBlockAt((getX() << 4) | x, y, (getZ() << 4) | z);
    }

    /**
     * 청크를 불러온다. Furnace 는 동기로 불러오지 않는다 — 이미 로드돼 있으면 true, 아니면 아무것도 하지 않고 false
     * (Paper 는 그 자리에서 불러오거나 만들고 true). 붙잡아 두려면 Furnace ChunkTickets 를 쓴다.
     */
    /** Paper: 이 청크를 내린다(저장). */
    boolean unload(boolean save);

    /** Paper: unload(true). */
    boolean unload();

    boolean load(boolean generate);

    /** load(true). */
    boolean load();

    /**
     * 이 청크 안(엔티티 위치 기준)의 엔티티(플레이어 포함). 이 청크를 가진 region 스레드에서만(아니면 ThreadOwnershipException — 전역 스레드의
     * 동기 작업은 region 을 빌려 읽는다). 로드되지 않았으면 빈 배열(Paper 는 불러온다).
     */
    org.bukkit.entity.Entity[] getEntities();

    /** 지금 이 청크가 어디까지 처리되는가. */
    LoadLevel getLoadLevel();

    /**
     * An enum to specify the load level of a chunk.
     */
    public enum LoadLevel {

        /**
         * No game logic is processed, world generation may still occur.
         */
        INACCESSIBLE,
        /**
         * Most game logic is not processed, including entities and redstone.
         */
        BORDER,
        /**
         * All game logic except entities is processed.
         */
        TICKING,
        /**
         * All game logic is processed.
         */
        ENTITY_TICKING,
        /**
         * This chunk is not loaded.
         */
        UNLOADED;
    }

    // Paper start
    /**
     * @return The Chunks X and Z coordinates packed into a long
     */
    default long getChunkKey() {
        return getChunkKey(getX(), getZ());
    }

    /**
     * @param loc Location to get chunk key
     * @return Location's chunk coordinates packed into a long
     */
    static long getChunkKey(@NotNull Location loc) {
        return getChunkKey((int) Math.floor(loc.getX()) >> 4, (int) Math.floor(loc.getZ()) >> 4);
    }

    /**
     * @param x X Coordinate
     * @param z Z Coordinate
     * @return Chunk coordinates packed into a long
     */
    static long getChunkKey(int x, int z) {
        return (long) x & 0xffffffffL | ((long) z & 0xffffffffL) << 32;
    }


    /** Gets all generated structures that intersect this chunk (Paper Chunk#getStructures). */
    @org.jetbrains.annotations.NotNull java.util.Collection<org.bukkit.generator.structure.GeneratedStructure> getStructures();

    @org.jetbrains.annotations.NotNull java.util.Collection<org.bukkit.generator.structure.GeneratedStructure> getStructures(@org.jetbrains.annotations.NotNull org.bukkit.generator.structure.Structure structure);
}

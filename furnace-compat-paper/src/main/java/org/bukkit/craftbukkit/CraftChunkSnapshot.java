package org.bukkit.craftbukkit;

import org.bukkit.ChunkSnapshot;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Biome;
import org.bukkit.block.data.BlockData;
import org.domi.furnace.compat.paper.SnapshotCells;

/** Paper CraftChunkSnapshot: 청크 사본. 요청하지 않은 값(빛·높이·바이옴)을 읽으면 Paper 와 같은 IllegalStateException. */
public class CraftChunkSnapshot implements ChunkSnapshot {

    private final int x, z;
    private final String world;
    private final SnapshotCells cap;
    private final boolean includeMaxBlockY, includeBiome, includeBiomeTempRain;
    private final long captureFullTime;
    /** 이름 → 바이옴(이 사본에서 읽은 것만). */
    private final java.util.concurrent.ConcurrentHashMap<String, Biome> biomes = new java.util.concurrent.ConcurrentHashMap<>();

    public CraftChunkSnapshot(int x, int z, String world, SnapshotCells cap, boolean includeMaxBlockY, boolean includeBiome, boolean includeBiomeTempRain,
                              long captureFullTime) {
        this.x = x;
        this.z = z;
        this.world = world;
        this.cap = cap;
        this.includeMaxBlockY = includeMaxBlockY;
        this.includeBiome = includeBiome || includeBiomeTempRain;
        this.includeBiomeTempRain = includeBiomeTempRain;
        this.captureFullTime = captureFullTime;
    }

    @Override public int getX() { return x; }

    @Override public int getZ() { return z; }

    @Override public String getWorldName() { return world; }

    /** Paper 의 비공개 메서드: 그 높이가 든 16칸 토막 번호. */
    private int getSectionIndex(int py) { return py - cap.minY() >> 4; }

    /** Paper 의 비공개 메서드: 좌표 범위 검사. */
    private void validateChunkCoordinates(int px, int py, int pz) { validate(px, py, pz); }

    private void validate(int px, int py, int pz) {
        if (px < 0 || px > 15) throw new IllegalArgumentException(String.format("x out of range (expected 0-15, got %s)", px));
        int min = cap.minY(), max = cap.minY() + cap.height() - 1;
        if (py < min || py > max) throw new IllegalArgumentException(String.format("y out of range (expected %s-%s, got %s)", min, max, py));
        if (pz < 0 || pz > 15) throw new IllegalArgumentException(String.format("z out of range (expected 0-15, got %s)", pz));
    }

    @Override
    public Material getBlockType(int px, int py, int pz) {
        validate(px, py, pz);
        return cap.block(px, py, pz).getMaterial();
    }

    @Override
    public BlockData getBlockData(int px, int py, int pz) {
        validate(px, py, pz);
        return cap.block(px, py, pz).clone();
    }

    @Override
    public int getData(int px, int py, int pz) {
        validate(px, py, pz);
        return org.domi.furnace.compat.paper.LegacyBlockData.of(cap.block(px, py, pz).getAsString());
    }

    @Override
    public int getBlockSkyLight(int px, int py, int pz) {
        if (!cap.hasLight()) throw new IllegalStateException("ChunkSnapshot created without light data. Please call getSnapshot with includeLightData=true");
        validate(px, py, pz);
        return cap.light(true, px, py, pz);
    }

    @Override
    public int getBlockEmittedLight(int px, int py, int pz) {
        if (!cap.hasLight()) throw new IllegalStateException("ChunkSnapshot created without light data. Please call getSnapshot with includeLightData=true");
        validate(px, py, pz);
        return cap.light(false, px, py, pz);
    }

    @Override
    public int getHighestBlockYAt(int px, int pz) {
        if (!includeMaxBlockY) throw new IllegalStateException("ChunkSnapshot created without height map. Please call getSnapshot with includeMaxblocky=true");
        validate(px, cap.minY(), pz);
        return cap.highest(px, pz);
    }

    @Override public Biome getBiome(int px, int pz) { return getBiome(px, 0, pz); }

    private String biomeName(int px, int py, int pz) {
        if (!includeBiome) throw new IllegalStateException("ChunkSnapshot created without biome. Please call getSnapshot with includeBiome=true");
        validate(px, py, pz);
        return cap.biome(px, py, pz);
    }

    @Override
    public Biome getBiome(int px, int py, int pz) { return biome(biomeName(px, py, pz)); }

    private Biome biome(String name) {
        Biome b = biomes.get(name);
        if (b == null) {
            NamespacedKey k = NamespacedKey.fromString(name);
            b = k == null ? null : org.bukkit.Registry.BIOME.get(k);
            if (b == null) b = Biome.CUSTOM;
            biomes.put(name, b);
        }
        return b;
    }

    @Override public double getRawBiomeTemperature(int px, int pz) { return getRawBiomeTemperature(px, 0, pz); }

    @Override
    public double getRawBiomeTemperature(int px, int py, int pz) {
        if (!includeBiomeTempRain) throw new IllegalStateException("ChunkSnapshot created without biome. Please call getSnapshot with includeBiome=true");
        String name = biomeName(px, py, pz);
        return org.domi.furnace.compat.paper.Compat.furnace().gameRegistries().biomeTemperature(name, (x << 4) + px, py, (z << 4) + pz);
    }

    @Override public long getCaptureFullTime() { return captureFullTime; }

    @Override
    public boolean isSectionEmpty(int sy) { return cap.sectionEmpty(sy); }

    @Override
    public boolean contains(BlockData block) {
        if (block == null) throw new IllegalArgumentException("Block cannot be null");
        return cap.containsBlock(block.getAsString());
    }

    @Override
    public boolean contains(Biome biome) {
        if (biome == null) throw new IllegalArgumentException("Biome cannot be null");
        return cap.containsBiome(name -> biome(name) == biome);
    }
}

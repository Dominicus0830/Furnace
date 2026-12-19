package org.bukkit.craftbukkit;

import java.util.List;
import org.bukkit.ChunkSnapshot;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Biome;
import org.bukkit.block.data.BlockData;
import org.domi.furnace.api.world.ChunkCapture;
import org.domi.furnace.compat.paper.CompatBlockData;

/** Paper CraftChunkSnapshot: 청크 사본. 요청하지 않은 값(빛·높이·바이옴)을 읽으면 Paper 와 같은 IllegalStateException. */
public class CraftChunkSnapshot implements ChunkSnapshot {

    private final int x, z;
    private final String world;
    private final ChunkCapture cap;
    private final boolean includeMaxBlockY, includeBiome, includeBiomeTempRain;
    private final long captureFullTime;
    private final BlockData[] data;
    private final Biome[] biomes;

    public CraftChunkSnapshot(int x, int z, String world, ChunkCapture cap, boolean includeMaxBlockY, boolean includeBiome, boolean includeBiomeTempRain,
                              long captureFullTime) {
        this.x = x;
        this.z = z;
        this.world = world;
        this.cap = cap;
        this.includeMaxBlockY = includeMaxBlockY;
        this.includeBiome = includeBiome || includeBiomeTempRain;
        this.includeBiomeTempRain = includeBiomeTempRain;
        this.captureFullTime = captureFullTime;
        this.data = new BlockData[cap.palette().size()];
        this.biomes = new Biome[cap.biomes().size()];
    }

    @Override public int getX() { return x; }

    @Override public int getZ() { return z; }

    @Override public String getWorldName() { return world; }

    private void validate(int px, int py, int pz) {
        if (px < 0 || px > 15) throw new IllegalArgumentException(String.format("x out of range (expected 0-15, got %s)", px));
        int min = cap.minY(), max = cap.minY() + cap.height() - 1;
        if (py < min || py > max) throw new IllegalArgumentException(String.format("y out of range (expected %s-%s, got %s)", min, max, py));
        if (pz < 0 || pz > 15) throw new IllegalArgumentException(String.format("z out of range (expected 0-15, got %s)", pz));
    }

    private int at(int px, int py, int pz) { return ((py - cap.minY()) * 16 + pz) * 16 + px; }

    @Override
    public Material getBlockType(int px, int py, int pz) { return getBlockData(px, py, pz).getMaterial(); }

    @Override
    public BlockData getBlockData(int px, int py, int pz) {
        validate(px, py, pz);
        int pi = cap.blocks()[at(px, py, pz)];
        BlockData d = data[pi];
        if (d == null) d = data[pi] = CompatBlockData.of(cap.palette().get(pi));
        return d.clone();
    }

    @Override
    public int getData(int px, int py, int pz) {
        validate(px, py, pz);
        return org.domi.furnace.compat.paper.LegacyBlockData.of(getBlockData(px, py, pz).getAsString());
    }

    @Override
    public int getBlockSkyLight(int px, int py, int pz) {
        if (cap.skyLight() == null) throw new IllegalStateException("ChunkSnapshot created without light data. Please call getSnapshot with includeLightData=true");
        validate(px, py, pz);
        return cap.skyLight()[at(px, py, pz)];
    }

    @Override
    public int getBlockEmittedLight(int px, int py, int pz) {
        if (cap.blockLight() == null) throw new IllegalStateException("ChunkSnapshot created without light data. Please call getSnapshot with includeLightData=true");
        validate(px, py, pz);
        return cap.blockLight()[at(px, py, pz)];
    }

    @Override
    public int getHighestBlockYAt(int px, int pz) {
        if (!includeMaxBlockY) throw new IllegalStateException("ChunkSnapshot created without height map. Please call getSnapshot with includeMaxblocky=true");
        validate(px, cap.minY(), pz);
        return cap.highest()[pz * 16 + px];
    }

    @Override public Biome getBiome(int px, int pz) { return getBiome(px, 0, pz); }

    private int biomeIndex(int px, int py, int pz) {
        if (!includeBiome) throw new IllegalStateException("ChunkSnapshot created without biome. Please call getSnapshot with includeBiome=true");
        validate(px, py, pz);
        return cap.biomeIds()[(((py - cap.minY()) >> 2) * 4 + (pz >> 2)) * 4 + (px >> 2)];
    }

    @Override
    public Biome getBiome(int px, int py, int pz) {
        int bi = biomeIndex(px, py, pz);
        Biome b = biomes[bi];
        if (b == null) {
            NamespacedKey k = NamespacedKey.fromString(cap.biomes().get(bi));
            b = k == null ? null : Biome.byKey(k);
            biomes[bi] = b = b != null ? b : Biome.CUSTOM;
        }
        return b;
    }

    @Override public double getRawBiomeTemperature(int px, int pz) { return getRawBiomeTemperature(px, 0, pz); }

    @Override
    public double getRawBiomeTemperature(int px, int py, int pz) {
        if (!includeBiomeTempRain) throw new IllegalStateException("ChunkSnapshot created without biome. Please call getSnapshot with includeBiome=true");
        int bi = biomeIndex(px, py, pz);
        return org.domi.furnace.compat.paper.Compat.furnace().gameRegistries().biomeTemperature(cap.biomes().get(bi), (x << 4) + px, py, (z << 4) + pz);
    }

    @Override public long getCaptureFullTime() { return captureFullTime; }

    @Override
    public boolean isSectionEmpty(int sy) { return cap.sectionEmpty()[sy]; }

    @Override
    public boolean contains(BlockData block) {
        if (block == null) throw new IllegalArgumentException("Block cannot be null");
        String want = block.getAsString();
        List<org.domi.furnace.api.world.BlockData> pal = cap.palette();
        for (int i = 0; i < pal.size(); i++) {
            if (data[i] == null) data[i] = CompatBlockData.of(pal.get(i));
            if (data[i].getAsString().equals(want)) return true;
        }
        return false;
    }

    @Override
    public boolean contains(Biome biome) {
        if (biome == null) throw new IllegalArgumentException("Biome cannot be null");
        for (int i = 0; i < cap.biomes().size(); i++) if (getBiomeByIndex(i) == biome) return true;
        return false;
    }

    private Biome getBiomeByIndex(int bi) {
        Biome b = biomes[bi];
        if (b == null) {
            NamespacedKey k = NamespacedKey.fromString(cap.biomes().get(bi));
            b = k == null ? null : Biome.byKey(k);
            biomes[bi] = b = b != null ? b : Biome.CUSTOM;
        }
        return b;
    }
}

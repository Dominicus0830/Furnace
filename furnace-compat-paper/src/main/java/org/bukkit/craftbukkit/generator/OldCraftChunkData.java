package org.bukkit.craftbukkit.generator;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Biome;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.ChunkGenerator;
import org.domi.furnace.api.worldgen.GenerationChunk;
import org.domi.furnace.compat.paper.BukkitChunkGenerators;
import org.domi.furnace.compat.paper.Compat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.bukkit.craftbukkit.block.data.CraftBlockData;

/**
 * Paper OldCraftChunkData({@code Server#createChunkData}) — 옛 generateChunkData 가 돌려주는 NMS 섹션 묶음(Paper 처럼 플러그인이 배열을 직접 만진다). 손댄 섹션(16칸 높이)만 생기고,
 * 생긴 섹션은 청크의 그 섹션 블록을 통째로 갈아 끼운다(안 놓은 칸은 공기, 바이옴은 그대로). T-264 P2c-3, 옛 BukkitChunkGenerators$OldChunkData.
 * 생성자·{@link #applyTo} 는 Furnace 전용이라 패키지 전용이고 호환 계층은 CraftAccess 로 부른다.
 */
@Deprecated
public final class OldCraftChunkData implements ChunkGenerator.ChunkData {
    private final int minHeight, maxHeight;
    private LevelChunkSection[] sections;
    private final Registry<net.minecraft.world.level.biome.Biome> biomes;
    private java.util.Set<BlockPos> tiles;
    private final java.util.Set<BlockPos> lights = new java.util.HashSet<>();

    public OldCraftChunkData(int minHeight, int maxHeight, Registry<net.minecraft.world.level.biome.Biome> biomes) {
        this.minHeight = minHeight;
        this.maxHeight = maxHeight;
        this.biomes = biomes;
        this.sections = new LevelChunkSection[(((maxHeight - 1) >> 4) + 1) - (minHeight >> 4)];
    }

    public OldCraftChunkData(int minHeight, int maxHeight, Registry<net.minecraft.world.level.biome.Biome> biomes, org.bukkit.World world) {
        this(minHeight, maxHeight, biomes);
    }

    OldCraftChunkData(int minHeight, int maxHeight) {
        this(minHeight, maxHeight, net.minecraft.core.RegistryAccess.SERVER.registryOrThrow(net.minecraft.core.registries.Registries.BIOME));
    }

    @Override public int getMinHeight() { return minHeight; }
    @Override public int getMaxHeight() { return maxHeight; }

    @Override
    public Biome getBiome(int x, int y, int z) { throw new UnsupportedOperationException("Unsupported, in older chunk generator api"); }

    @Override public void setBlock(int x, int y, int z, Material material) { setBlock(x, y, z, material.createBlockData()); }

    @Override
    public void setBlock(int x, int y, int z, BlockData blockData) { setBlock(x, y, z, ((CraftBlockData) blockData).getState()); }

    public void setBlock(int x, int y, int z, net.minecraft.world.level.block.state.BlockState type) {
        if (x != (x & 0xf) || y < minHeight || y >= maxHeight || z != (z & 0xf)) return;
        getChunkSection(y, true).setBlockState(x, y & 0xf, z, type);
        if (type.getLightEmission() > 0) lights.add(new BlockPos(x, y, z));
        else lights.remove(new BlockPos(x, y, z));
        if (type.hasBlockEntity()) {
            if (tiles == null) tiles = new java.util.HashSet<>();
            tiles.add(new BlockPos(x, y, z));
        }
    }

    @Override
    public void setRegion(int xMin, int yMin, int zMin, int xMax, int yMax, int zMax, Material material) {
        setRegion(xMin, yMin, zMin, xMax, yMax, zMax, material.createBlockData());
    }

    @Override
    public void setRegion(int xMin, int yMin, int zMin, int xMax, int yMax, int zMax, BlockData blockData) {
        setRegion(xMin, yMin, zMin, xMax, yMax, zMax, ((CraftBlockData) blockData).getState());
    }

    public void setRegion(int xMin, int yMin, int zMin, int xMax, int yMax, int zMax, net.minecraft.world.level.block.state.BlockState type) {
        int[] r = BukkitChunkGenerators.clamp(xMin, yMin, zMin, xMax, yMax, zMax, minHeight, maxHeight);
        if (r == null) return;
        for (int y = r[1]; y < r[4]; y++) {
            for (int x = r[0]; x < r[3]; x++) {
                for (int z = r[2]; z < r[5]; z++) setBlock(x, y, z, type);
            }
        }
    }

    @Override
    public Material getType(int x, int y, int z) { return Compat.material(CraftBlockData.fromData(getTypeId(x, y, z)).furnace().type()); }

    @Override
    public BlockData getBlockData(int x, int y, int z) { return CraftBlockData.fromData(getTypeId(x, y, z)); }

    public net.minecraft.world.level.block.state.BlockState getTypeId(int x, int y, int z) {
        if (x != (x & 0xf) || y < minHeight || y >= maxHeight || z != (z & 0xf)) return Blocks.AIR.defaultBlockState();
        LevelChunkSection section = getChunkSection(y, false);
        return section == null ? Blocks.AIR.defaultBlockState() : section.getBlockState(x, y & 0xf, z);
    }

    private LevelChunkSection getChunkSection(int y, boolean create) {
        int i = (y - minHeight) >> 4;
        LevelChunkSection section = sections[i];
        if (create && section == null) sections[i] = section = new LevelChunkSection(biomes);
        return section;
    }

    LevelChunkSection[] getRawChunkData() { return sections; }

    public void setRawChunkData(LevelChunkSection[] sections) { this.sections = sections; }

    java.util.Set<BlockPos> getTiles() { return tiles; }

    public java.util.Set<BlockPos> getLights() { return lights; }

    /** 생긴 섹션을 청크에 갈아 끼운다(CustomChunkGenerator#buildSurface 의 옛 길). */
    void applyTo(GenerationChunk chunk) {
        int base = chunk.minY();
        int count = Math.min(sections.length, (chunk.maxY() + 1 - base + 15) >> 4);
        var air = org.domi.furnace.api.world.BlockData.AIR;
        for (int sec = 0; sec < count; sec++) {
            LevelChunkSection s = sections[sec];
            if (s == null) continue;
            int y0 = base + (sec << 4);
            for (int i = 0; i < 4096; i++) {
                var state = s.getBlockState(i & 15, i >> 8, (i >> 4) & 15);
                chunk.setBlock(i & 15, y0 + (i >> 8), (i >> 4) & 15, state.isAir() && state.is(Blocks.AIR) ? air : CraftBlockData.fromData(state).furnace());
            }
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public org.bukkit.material.MaterialData getTypeAndData(int x, int y, int z) {
        Material type = getType(x, y, z);
        return org.domi.furnace.compat.paper.LegacyMaterials.toLegacyData(type);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void setBlock(int x, int y, int z, org.bukkit.material.MaterialData material) {
        setBlock(x, y, z, Bukkit.getUnsafe().fromLegacy(material));
    }

    @Override
    @SuppressWarnings("deprecation")
    public void setRegion(int xMin, int yMin, int zMin, int xMax, int yMax, int zMax, org.bukkit.material.MaterialData material) {
        setRegion(xMin, yMin, zMin, xMax, yMax, zMax, Bukkit.getUnsafe().fromLegacy(material));
    }
}

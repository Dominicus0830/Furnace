package org.bukkit;

import org.bukkit.block.Biome;
import org.bukkit.block.data.BlockData;

/** Paper 1.21.1 ChunkSnapshot: 청크 한 개의 읽기 전용 사본(만든 때의 값). 좌표는 청크 안 0..15, y 는 월드 높이. */
public interface ChunkSnapshot {

    int getX();

    int getZ();

    String getWorldName();

    Material getBlockType(int x, int y, int z);

    BlockData getBlockData(int x, int y, int z);

    /** 옛 데이터 값(0..15). */
    int getData(int x, int y, int z);

    int getBlockSkyLight(int x, int y, int z);

    int getBlockEmittedLight(int x, int y, int z);

    int getHighestBlockYAt(int x, int z);

    Biome getBiome(int x, int z);

    Biome getBiome(int x, int y, int z);

    double getRawBiomeTemperature(int x, int z);

    double getRawBiomeTemperature(int x, int y, int z);

    long getCaptureFullTime();

    boolean isSectionEmpty(int sy);

    boolean contains(BlockData block);

    boolean contains(Biome biome);
}

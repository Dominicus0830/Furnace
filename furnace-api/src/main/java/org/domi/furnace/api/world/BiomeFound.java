// 바이옴 찾기 결과(World.locateBiomeNow): 바이옴 키와 찾은 블록 좌표.
package org.domi.furnace.api.world;

/** @param biome 바이옴 키(minecraft:plains) */
public record BiomeFound(String biome, int x, int y, int z) {}

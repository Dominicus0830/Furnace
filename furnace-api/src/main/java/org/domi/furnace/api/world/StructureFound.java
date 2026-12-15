// 구조물 찾기 결과(World.locateStructureNow): 구조물 키와 찾은 블록 좌표(시작 청크 모서리 + 바닐라 locate_offset).
package org.domi.furnace.api.world;

/** @param structure 구조물 키(minecraft:village_plains) */
public record StructureFound(String structure, int x, int y, int z) {}

// 구조물 시작점 하나의 관측 사본(Paper GeneratedStructure): 구조물 키, 시작 청크, 전체 상자와 조각 상자들.
package org.domi.furnace.api.world;

import java.util.List;

/**
 * @param structure 구조물 키(minecraft:village_plains …)
 * @param box       시작점의 전체 상자(바닐라 StructureStart.getBoundingBox — adjustBoundingBox 적용)
 * @param pieces    조각 상자들(생성 순서)
 */
public record StructureStartInfo(String structure, int chunkX, int chunkZ, Box box, List<Box> pieces) {

    public StructureStartInfo {
        pieces = List.copyOf(pieces);
    }

    /** 칸 단위 닫힌 상자(min·max 모두 포함). */
    public record Box(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        /** 바닐라 BoundingBox.isInside(pos) */
        public boolean contains(int x, int y, int z) { return x >= minX && x <= maxX && z >= minZ && z <= maxZ && y >= minY && y <= maxY; }
    }
}

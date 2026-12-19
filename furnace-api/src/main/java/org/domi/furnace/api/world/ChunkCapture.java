package org.domi.furnace.api.world;

import java.util.List;

/**
 * 한 청크의 읽기 전용 사본(Paper ChunkSnapshot 용). 칸 순서는 {@code ((y - minY) * 16 + z) * 16 + x}(청크 안 x·z 0..15).
 * 빛 배열은 요청하지 않았으면 null. 바이옴은 4x4x4 칸 단위로 {@code (((y - minY) >> 2) * 4 + (z >> 2)) * 4 + (x >> 2)}.
 *
 * @param blocks      팔레트 번호
 * @param palette     서로 다른 블록 상태
 * @param skyLight    하늘빛(0..15), 없으면 null
 * @param blockLight  블록빛(0..15), 없으면 null
 * @param highest     열(z*16+x)마다 가장 높은 블록의 y(없으면 minY - 1)
 * @param biomeIds    바이옴 번호(biomes 목록의 위치)
 * @param sectionEmpty 16칸 구역마다 공기뿐인가
 */
public record ChunkCapture(int minY, int height, int[] blocks, List<BlockData> palette, byte[] skyLight, byte[] blockLight, int[] highest,
                           int[] biomeIds, List<String> biomes, boolean[] sectionEmpty) {}

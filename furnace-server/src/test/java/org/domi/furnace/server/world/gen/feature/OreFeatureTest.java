package org.domi.furnace.server.world.gen.feature;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.domi.furnace.server.world.ChunkColumn;
import org.domi.furnace.server.world.gen.carver.WorldgenRandom;
import org.junit.jupiter.api.Test;

class OreFeatureTest {

    @Test
    void oreFeature_placesOreBlocks() {
        int stoneId = 1;
        int ironOreId = 2;
        ChunkColumn col = new ChunkColumn(6);
        int[] blockIds = new int[ChunkColumn.SECTION_COUNT * 4096];
        java.util.Arrays.fill(blockIds, stoneId);
        col.loadGenerated(blockIds, new int[ChunkColumn.SECTION_COUNT * 64]);
        FeatureWorldView view = new FeatureWorldView(col, 0, 0, new int[ChunkColumn.SECTION_COUNT * 64]);
        OreFeature ore = new OreFeature(List.of(new OreFeature.Target(stoneId, ironOreId)), 9, 0.0f);
        WorldgenRandom random = new WorldgenRandom();
        random.setSeed(42L);

        assertTrue(ore.place(view, random, 8, 0, 8));

        long ironCount = countBlock(col, ironOreId);
        assertTrue(ironCount > 0, "ironCount=" + ironCount);
    }

    /** 데이터 팩이 태그를 비우면(바꿀 블록 없음) 광석이 하나도 없고, always_true(null)면 무엇이든 바꾼다. */
    @Test
    void anEmptyTagReplacesNothing() {
        assertEquals(0, placed(new OreFeature.Target(List.of(), OreFeature.Target.ALWAYS, 2)));
        assertTrue(placed(new OreFeature.Target(null, OreFeature.Target.ALWAYS, 2)) > 0);
    }

    /** random_block_match: 확률만큼만, 상태가 맞을 때만 난수를 한 번 쓴다. */
    @Test
    void randomRuleTestsDrawOnlyWhenTheStateMatches() {
        assertEquals(0, placed(new OreFeature.Target(List.of(1), 0.0f, 2)));
        assertTrue(placed(new OreFeature.Target(List.of(1), 1.0f, 2)) > 0);
        WorldgenRandom a = new WorldgenRandom(), b = new WorldgenRandom();
        a.setSeed(7L);
        b.setSeed(7L);
        OreFeature.Target half = new OreFeature.Target(List.of(1), 0.5f, 2);
        assertFalse(half.matches(5, a));
        assertEquals(b.nextFloat() < 0.5f, half.matches(1, a));
        assertEquals(b.nextFloat(), a.nextFloat());
    }

    private static long placed(OreFeature.Target target) {
        ChunkColumn col = new ChunkColumn(6);
        int[] blockIds = new int[ChunkColumn.SECTION_COUNT * 4096];
        java.util.Arrays.fill(blockIds, 1);
        col.loadGenerated(blockIds, new int[ChunkColumn.SECTION_COUNT * 64]);
        WorldgenRandom random = new WorldgenRandom();
        random.setSeed(42L);
        new OreFeature(List.of(target), 9, 0.0f).place(new FeatureWorldView(col, 0, 0, new int[ChunkColumn.SECTION_COUNT * 64]), random, 8, 0, 8);
        return countBlock(col, 2);
    }

    private static long countBlock(ChunkColumn col, int stateId) {
        long count = 0;
        for (int y = ChunkColumn.MIN_Y; y < ChunkColumn.MIN_Y + ChunkColumn.SECTION_COUNT * 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    if (col.getBlock(x, y, z) == stateId) count++;
                }
            }
        }
        return count;
    }
}

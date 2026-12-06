package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.*;

import ca.spottedleaf.moonrise.common.util.CoordinateUtils;
import ca.spottedleaf.moonrise.common.util.WorldUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

/** Moonrise CoordinateUtils·WorldUtil: 키가 바닐라 asLong 과 같고 좌표를 되돌릴 수 있다. */
class NmsMoonriseUtilTest {

    @Test
    void chunkKeysMatchVanillaAsLong() {
        for (int[] c : new int[][] {{0, 0}, {5, -7}, {-1, -1}, {1875000, -1875000}, {Integer.MIN_VALUE, Integer.MAX_VALUE}}) {
            long k = CoordinateUtils.getChunkKey(c[0], c[1]);
            assertEquals(ChunkPos.asLong(c[0], c[1]), k);
            assertEquals(c[0], CoordinateUtils.getChunkX(k));
            assertEquals(c[1], CoordinateUtils.getChunkZ(k));
            assertEquals(k, CoordinateUtils.getChunkKey(new ChunkPos(c[0], c[1])));
        }
        assertEquals(CoordinateUtils.getChunkKey(-1, 2), CoordinateUtils.getChunkKey(new BlockPos(-1, 70, 47)));
        assertEquals(-1, CoordinateUtils.getChunkCoordinate(-0.5));
        assertEquals(3, CoordinateUtils.getChunkCoordinate(48.0));
    }

    @Test
    void sectionKeysMatchVanillaAsLongAndRoundTrip() {
        for (int[] s : new int[][] {{0, 0, 0}, {3, -4, 9}, {-2, 19, -100000}, {500000, -64, -500000}}) {
            long k = CoordinateUtils.getChunkSectionKey(s[0], s[1], s[2]);
            assertEquals(SectionPos.asLong(s[0], s[1], s[2]), k);
            assertEquals(s[0], CoordinateUtils.getChunkSectionX(k));
            assertEquals(s[1], CoordinateUtils.getChunkSectionY(k));
            assertEquals(s[2], CoordinateUtils.getChunkSectionZ(k));
        }
        assertEquals(CoordinateUtils.getChunkSectionKey(-1, -5, 2), CoordinateUtils.getChunkSectionKey(new BlockPos(-1, -70, 47)));
    }

    @Test
    void worldHeightRangesAreInclusive() {
        var h = net.minecraft.world.level.LevelHeightAccessor.create(-64, 384);
        assertEquals(-4, WorldUtil.getMinSection(h));
        assertEquals(19, WorldUtil.getMaxSection(h));
        assertEquals(24, WorldUtil.getTotalSections(h));
        assertEquals(-5, WorldUtil.getMinLightSection(h));
        assertEquals(20, WorldUtil.getMaxLightSection(h));
        assertEquals(26, WorldUtil.getTotalLightSections(h));
        assertEquals(-64, WorldUtil.getMinBlockY(h));
        assertEquals(319, WorldUtil.getMaxBlockY(h));
        assertEquals("null world", WorldUtil.getWorldName(null));
    }
}

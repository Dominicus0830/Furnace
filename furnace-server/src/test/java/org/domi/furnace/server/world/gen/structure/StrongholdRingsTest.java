// 요새 자리는 물어본 것만 그때 구한다 — 한꺼번에 구하던 때와 위치·판정·가장 가까운 요새가 모두 같다.
package org.domi.furnace.server.world.gen.structure;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.gen.NoiseWorldSource;
import org.junit.jupiter.api.Test;

class StrongholdRingsTest {

    private static final String STRONGHOLD = "minecraft:stronghold";

    private static NoiseWorldSource world(long seed) {
        return NoiseWorldSource.overworld(seed, BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt"), RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"));
    }

    private static StructureRegistry.SetDef set(NoiseWorldSource g) { return g.structureEngine().registry().sets().get("minecraft:strongholds"); }

    /** 고치기 전(첫 청크 생성 때 한꺼번에 계산) 배열의 해시. 1.21.10 부터 벚나무 숲 쪽으로도 끌린다(stronghold_biased_to). */
    @Test
    void positionsUnchanged() {
        assertEquals(-1792316648, Arrays.hashCode(world(0L).structureEngine().ringPositions(set(world(0L)))));
        assertEquals(-551688250, Arrays.hashCode(world(-4172144997902289642L).structureEngine().ringPositions(set(world(0L)))));
    }

    @Test
    void chunkCheckAgreesWithPositions() {
        NoiseWorldSource g = world(12345L), all = world(12345L);
        long[] ring = all.structureEngine().ringPositions(set(all));
        assertEquals(128, ring.length);
        StructureEngine e = g.structureEngine();
        StructureEngine.Rings raw = e.rings(set(g));
        for (int n = 0; n < ring.length; n++) {
            int cx = (int) (ring[n] >> 32), cz = (int) ring[n];
            assertTrue(Math.abs(cx - raw.rx[n]) <= StructureEngine.RING_SHIFT && Math.abs(cz - raw.rz[n]) <= StructureEngine.RING_SHIFT, "자리 " + n);
        }
        for (int n = 0; n < 6; n++) {   // 옮기기 전 자리 둘레를 넉넉히 훑어 옛 판정(배열에 있는가)과 견준다
            for (int dx = -10; dx <= 10; dx++) for (int dz = -10; dz <= 10; dz++) {
                int cx = raw.rx[n] + dx, cz = raw.rz[n] + dz;
                boolean want = Arrays.stream(ring).anyMatch(k -> k == StructureEngine.packRing(cx, cz));
                assertEquals(want, e.isStructureChunk(set(g), cx, cz), cx + "," + cz);
            }
        }
    }

    @Test
    void nearestMatchesFullScan() {
        NoiseWorldSource g = world(12345L), all = world(12345L);
        StructureEngine e = all.structureEngine();
        long[] ring = e.ringPositions(set(all));
        Random r = new Random(5);
        for (int i = 0; i < 40; i++) {
            int span = i < 20 ? 3000 : 26000;
            int ox = r.nextInt(-span, span), oz = r.nextInt(-span, span), oy = r.nextInt(-60, 300);
            StructureLocator.Found want = null;
            double best = Double.MAX_VALUE;
            for (long k : ring) {   // 옛 순서 그대로: 배열 차례로 보며 더 가까운 것만
                int cx = (int) (k >> 32), cz = (int) k;
                double dx = (cx << 4) + 8 - ox, dy = 32 - oy, dz = (cz << 4) + 8 - oz, d = dx * dx + dy * dy + dz * dz;
                if (d < best && STRONGHOLD.equals(e.startOf(set(all), cx, cz, all))) {
                    best = d;
                    want = new StructureLocator.Found(cx << 4, 0, cz << 4, STRONGHOLD);
                }
            }
            assertEquals(want, g.structureLocator().findNearest(List.of(STRONGHOLD), ox, oy, oz, 100), ox + "," + oy + "," + oz);
        }
    }
}

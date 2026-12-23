// 여러 스레드가 같은 자리를 한꺼번에 물어도 시작점은 혼자 계산한 것과 같고, 나눠 써도 되는 결과는 하나를 나눠 쓴다.
package org.domi.furnace.server.world.gen;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.gen.structure.StructureStart;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(value = 120, unit = TimeUnit.SECONDS, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class StructureStartsOnceTest {

    private static final int SIDE = 14, THREADS = 6;

    private static NoiseWorldSource source() {
        return NoiseWorldSource.overworld(12345L, BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt"),
                RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"));
    }

    private static String describe(List<StructureStart> starts) {
        StringBuilder b = new StringBuilder();
        for (StructureStart s : starts) {
            var x = s.boundingBox();
            b.append(s.structureId()).append(' ').append(x.minX()).append(' ').append(x.minY()).append(' ').append(x.minZ()).append(' ')
                    .append(x.maxX()).append(' ').append(x.maxY()).append(' ').append(x.maxZ()).append(' ').append(s.pieces().size()).append(';');
        }
        return b.toString();
    }

    @Test
    void sameStartsWhenAskedTogether() throws Exception {
        NoiseWorldSource alone = source(), shared = source();
        var pool = Executors.newFixedThreadPool(THREADS);
        try {
            var go = new CountDownLatch(1);
            List<Future<List<List<StructureStart>>>> asked = new ArrayList<>();
            for (int t = 0; t < THREADS; t++) {
                boolean beardFirst = t % 2 == 0;
                asked.add(pool.submit(() -> {
                    go.await();
                    if (beardFirst) shared.beardifierFor(500 + SIDE / 2, -300 + SIDE / 2);
                    List<List<StructureStart>> out = new ArrayList<>();
                    for (int i = 0; i < SIDE * SIDE; i++) out.add(shared.structureStartsFresh(500 + i % SIDE, -300 + i / SIDE));
                    return out;
                }));
            }
            go.countDown();
            int some = 0;
            for (int i = 0; i < SIDE * SIDE; i++) {
                String want = describe(alone.applyStructureStarts(500 + i % SIDE, -300 + i / SIDE));
                if (!want.isEmpty()) some++;
                List<StructureStart> cached = shared.cachedStructureStarts(500 + i % SIDE, -300 + i / SIDE);
                List<List<StructureStart>> seen = new ArrayList<>();
                for (var f : asked) {
                    List<StructureStart> got = f.get().get(i);
                    assertEquals(want, describe(got));
                    // 배치하면서 조각이 바뀌는 구조물은 부를 때마다 새 것이어야 한다
                    if (shared.cachedStructureStarts(500 + i % SIDE, -300 + i / SIDE) == null) for (var o : seen) assertNotSame(o, got);
                    seen.add(got);
                }
                if (cached != null && !cached.isEmpty()) for (var o : seen) assertSame(cached, o);
            }
            assertTrue(some > 0, "표본에 구조물이 없다");
        } finally {
            pool.shutdownNow();
        }
    }
}

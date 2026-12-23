// 구역 표: 넣기·빼기·다시 넣기를 섞어도 HashMap 과 같은 답을 주고, 쓰는 동안 잠금 없이 읽어도 남아 있는 구역을 놓치지 않는다.
package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class SectionTableTest {

    private static Regionizer.Section section(long key) { return new Regionizer.Section(key, null); }

    @Test
    void matchesHashMap() {
        SectionTable t = new SectionTable();
        Map<Long, Regionizer.Section> want = new HashMap<>();
        Random r = new Random(7);
        for (int step = 0; step < 200_000; step++) {
            int span = step < 100_000 ? 12 : 40;   // 처음에는 같은 키를 자주 다시 넣고, 뒤에는 표가 커지게
            long key = Regionizer.chunkKey(r.nextInt(-span, span), r.nextInt(-span, span));
            if (r.nextInt(5) < 3) {
                Regionizer.Section s = section(key);
                t.put(key, s);
                want.put(key, s);
            } else {
                t.remove(key);
                want.remove(key);
            }
            assertSame(want.get(key), t.get(key));
            long other = Regionizer.chunkKey(r.nextInt(-span, span), r.nextInt(-span, span));
            assertSame(want.get(other), t.get(other));
        }
        assertEquals(want.size(), t.size());
        Set<Regionizer.Section> seen = new HashSet<>();
        t.forEach(s -> assertTrue(seen.add(s)));
        assertEquals(new HashSet<>(want.values()), seen);
    }

    @Test
    void farthestCoordinates() {
        SectionTable t = new SectionTable();
        int far = Integer.MIN_VALUE >> 4 >> 1;   // 블록 좌표 끝의 청크를 가장 작은 구역으로 나눈 것
        for (int x : new int[] {far, -1, 0, -far - 1}) for (int z : new int[] {far, -1, 0, -far - 1}) {
            long key = Regionizer.chunkKey(x, z);
            assertNull(t.get(key));
            Regionizer.Section s = section(key);
            t.put(key, s);
            assertSame(s, t.get(key));
        }
        assertEquals(16, t.size());
    }

    @Test
    void readersNeverMissKeptSections() throws Exception {
        SectionTable t = new SectionTable();
        for (int i = 0; i < 40; i++) t.put(Regionizer.chunkKey(i, -i), section(Regionizer.chunkKey(i, -i)));
        AtomicBoolean stop = new AtomicBoolean();
        AtomicLong bad = new AtomicLong();
        Thread[] readers = new Thread[2];
        for (int n = 0; n < readers.length; n++) {
            readers[n] = new Thread(() -> {
                while (!stop.get()) {
                    for (int i = 0; i < 40; i++) {
                        long key = Regionizer.chunkKey(i, -i);
                        Regionizer.Section s = t.get(key);
                        if (s == null || s.key != key) bad.incrementAndGet();
                    }
                    for (int i = 0; i < 300; i++) {   // 들고 나는 구역은 없거나, 있으면 제 구역이다
                        long key = Regionizer.chunkKey(1000 + i, i);
                        Regionizer.Section s = t.get(key);
                        if (s != null && s.key != key) bad.incrementAndGet();
                    }
                }
            });
            readers[n].start();
        }
        Random r = new Random(3);
        for (int step = 0; step < 300_000; step++) {
            int i = r.nextInt(300);
            long key = Regionizer.chunkKey(1000 + i, i);
            if (r.nextBoolean()) t.put(key, section(key));
            else t.remove(key);
        }
        stop.set(true);
        for (Thread th : readers) th.join();
        assertEquals(0, bad.get());
    }

    /** 레벨의 청크 조회 캐시: 한 변 2^bits 안의 청크는 칸이 서로 겹치지 않는다. */
    @Test
    void chunkCacheSlotsDistinctInsideSquare() {
        for (int bits : new int[] {5, 6}) {
            int side = 1 << bits;
            for (int[] at : new int[][] {{0, 0}, {-1, 3}, {7, -9}}) {
                Set<Integer> slots = new HashSet<>();
                for (int x = 0; x < side; x++) for (int z = 0; z < side; z++) {
                    int s = RegionLevel.cacheSlot(at[0] * side + x, at[1] * side + z, bits);
                    assertTrue(s >= 0 && s < side * side);
                    assertTrue(slots.add(s));
                }
            }
        }
    }
}

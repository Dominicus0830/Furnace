// 틱 범위 밖에 있어 멈춰 둔 컨테이너(BlockTicks.stalled)가 결과를 바꾸지 않는지: 범위의 세대를 알려 주는 쪽과 모르는 쪽(매번 모두 다시 본다)에 같은 예약·
// 지우기·청크 꺼내기·합치기·범위 바꾸기를 하고, 실행 차례와 남은 예약(저장 순서)을 견준다.
package org.domi.furnace.server.block;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class BlockTicksStallTest {

    private static final int CHUNKS = 5;

    private static final class Side {
        final boolean epochs;
        BlockTicks ticks = new BlockTicks();
        final List<String> ran = new ArrayList<>();
        long sub;

        Side(boolean epochs) { this.epochs = epochs; }

        void schedule(BlockTicks to, SplittableRandom r, long now) {
            to.schedule(new Pos(r.nextInt(CHUNKS * 16), r.nextInt(4), r.nextInt(CHUNKS * 16)), r.nextInt(3), now + r.nextInt(-3, 12), r.nextInt(-1, 2),
                    r.nextInt(4) == 0 ? r.nextInt(6) : ++sub);   // 가끔 순번이 겹친다(동점 — waiting 순서가 결과를 정한다)
        }
    }

    private static void step(Side s, long seed, Set<Long> range, long epoch, long now) {
        SplittableRandom r = new SplittableRandom(seed);
        for (int n = r.nextInt(6); n > 0; n--) s.schedule(s.ticks, r, now);
        int cx = r.nextInt(CHUNKS), cz = r.nextInt(CHUNKS);
        switch (r.nextInt(12)) {
            case 0 -> s.ran.add("gone " + s.ticks.removeChunk(cx, cz));
            case 1 -> s.ran.add("cut " + s.ticks.removeIf(cx, cz, t -> (t.pos() & 1) == 0));
            case 2 -> {   // 이웃 region 과 합치기: 다른 표의 예약을 시계를 맞춰 옮겨 온다
                BlockTicks other = new BlockTicks();
                for (int n = 0; n < 5; n++) s.schedule(other, r, now + 7);
                other.tick(now + 7, 100, k -> false, s.epochs ? epoch : BlockTicks.NO_EPOCH, (p, t) -> fail());
                other.moveTo(s.ticks, k -> true, -7);
            }
            case 3 -> {   // 나누기: 일부 청크를 새 표로
                BlockTicks next = new BlockTicks();
                s.ticks.moveTo(next, k -> (k & 1) == 0, 3);
                next.moveTo(s.ticks, k -> true, -3);
            }
            default -> { }
        }
        SplittableRandom inner = r.split();
        s.ticks.tick(now, r.nextInt(5) == 0 ? 2 : 1000, range::contains, s.epochs ? epoch : BlockTicks.NO_EPOCH, (p, t) -> {
            s.ran.add(now + ":" + p + ":" + t);
            if (inner.nextInt(3) == 0) s.schedule(s.ticks, inner, now);
        });
    }

    @Test
    void stalledContainersRunAsIfCheckedEveryTick() {
        int ran = 0;
        for (int seed = 0; seed < 400; seed++) {
            SplittableRandom r = new SplittableRandom(seed);
            Side a = new Side(false), b = new Side(true);
            Set<Long> range = new HashSet<>();
            long epoch = 0;
            for (long now = 100; now < 220; now++) {
                if (r.nextInt(9) == 0) {
                    epoch++;
                    for (int n = r.nextInt(1, 6); n > 0; n--) {
                        long k = ChunkPredicateMemo.chunkKey(r.nextInt(CHUNKS), r.nextInt(CHUNKS));
                        if (!range.remove(k)) range.add(k);
                    }
                }
                long s = r.nextLong();
                step(a, s, range, epoch, now);
                step(b, s, range, epoch, now);
                assertEquals(a.ran, b.ran, "씨앗 " + seed + " 틱 " + now);
                assertEquals(a.ticks.size(), b.ticks.size());
            }
            for (int cx = 0; cx < CHUNKS; cx++) for (int cz = 0; cz < CHUNKS; cz++) assertEquals(a.ticks.chunkTicks(cx, cz), b.ticks.chunkTicks(cx, cz));
            ran += a.ran.size();
        }
        assertTrue(ran > 10_000, "예약이 충분히 돌았다: " + ran);
    }

    @Test
    void stalledContainerWaitsForNextEpoch() {
        BlockTicks t = new BlockTicks();
        t.schedule(new Pos(1, 0, 1), 0, 5, 0, 1);
        int[] asked = {0}, ran = {0};
        boolean[] in = {false};
        for (long now = 5; now < 10; now++) t.tick(now, 10, k -> { asked[0]++; return in[0]; }, 1, (p, y) -> ran[0]++);
        assertEquals(1, asked[0], "같은 세대에서는 한 번만 묻는다");
        in[0] = true;
        t.tick(10, 10, k -> { asked[0]++; return in[0]; }, 2, (p, y) -> ran[0]++);
        assertEquals(1, ran[0]);
    }

    /** 접었다 편 예약은 순서·값이 똑같고, 기다리는 동안 저장본을 떠도 접힌 채다. */
    @Test
    void packedTicksRoundTrip() {
        SplittableRandom r = new SplittableRandom(3);
        for (int round = 0; round < 300; round++) {
            int cx = r.nextInt(-200_000, 200_000), cz = r.nextInt(-200_000, 200_000), n = r.nextInt(1, 200);
            boolean wild = r.nextInt(3) == 0;
            List<BlockTicks.Tick> in = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                long pos = new Pos((cx << 4) + r.nextInt(16), r.nextInt(-2048, 2048), (cz << 4) + r.nextInt(16)).asLong();
                in.add(wild ? new BlockTicks.Tick(pos, r.nextInt(), r.nextLong(), r.nextInt(), r.nextLong())
                        : new BlockTicks.Tick(pos, r.nextInt(2) + 1, 1_000_000 + r.nextInt(3), r.nextInt(-3, 4), i - n));
            }
            List<BlockTicks.Scheduled> want = new ArrayList<>(), got = new ArrayList<>();
            for (BlockTicks.Tick t : in) want.add(new BlockTicks.Scheduled(t.pos, t.type, t.trigger + 5, t.priority, t.sub));
            PackedTicks.read(PackedTicks.write(in), n, 5, ChunkPredicateMemo.chunkKey(cx, cz), (p, t, w, pr, sub) -> got.add(new BlockTicks.Scheduled(p, t, w, pr, sub)));
            assertEquals(want, got);
        }
    }

    /** 불러온 땅처럼 청크마다 유체 예약이 많을 때 한 예약이 10바이트를 넘지 않는다. */
    @Test
    void waitingTicksAreSmall() {
        SplittableRandom r = new SplittableRandom(4);
        List<BlockTicks.Tick> in = new ArrayList<>();
        for (int i = 0; i < 100; i++) in.add(new BlockTicks.Tick(new Pos(r.nextInt(16), r.nextInt(-64, 63), r.nextInt(16)).asLong(), 1 + r.nextInt(2), 500, 0, i - 100));
        int bytes = PackedTicks.write(in).length;
        assertTrue(bytes < 1000, "예약 100개가 " + bytes + "바이트");
    }
}

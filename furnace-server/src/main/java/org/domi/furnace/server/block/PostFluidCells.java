// 후처리에서 흘릴 유체 칸(바닐라 ChunkAccess.postProcessing 가운데 유체 몫). 새 땅은 청크마다 천 개 안팎이고 청크가 BLOCK_TICKING 단계에 오를 때까지
// 남으므로 예약 틱 객체가 아니라 칸마다 정수 하나로 담는다. 한 청크의 칸은 넣은 순서로, 청크끼리는 먼저 넣은 청크부터 한 번씩만 흘린다.
package org.domi.furnace.server.block;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.LongPredicate;

/** 주인 region 스레드에서만. */
final class PostFluidCells {

    private static final class Cells {
        final long key;
        long order;
        int[] cells = new int[16];
        int size;

        Cells(long key, long order) {
            this.key = key;
            this.order = order;
        }

        /** y(부호 있는 21비트) | 종류 3비트 | z 4비트 | x 4비트. */
        void add(int x, int y, int z, int type) {
            if (size == cells.length) cells = Arrays.copyOf(cells, size * 2);
            cells[size++] = y << 11 | type << 8 | (z & 15) << 4 | x & 15;
        }

        Pos pos(int i) {
            int c = cells[i];
            return new Pos(((int) (key >> 32) << 4) + (c & 15), c >> 11, ((int) key << 4) + (c >> 4 & 15));
        }

        int type(int i) { return cells[i] >> 8 & 7; }
    }

    private final BlockTicks.LongMap<Cells> chunks = new BlockTicks.LongMap<>();
    private long nextOrder;
    /** 이 세대에서는 흘릴 청크가 없었다 — 새 칸이 오거나 세대가 바뀔 때까지 다시 묻지 않는다. */
    private long idleEpoch = BlockTicks.NO_EPOCH;

    /** 칸이 남은 청크가 없는가. */
    boolean isEmpty() { return chunks.size() == 0; }

    void add(Pos p, int type) {
        long key = ChunkPredicateMemo.chunkKey(p.x() >> 4, p.z() >> 4);
        Cells c = chunks.get(key);
        if (c == null) chunks.put(key, c = new Cells(key, nextOrder++));
        c.add(p.x(), p.y(), p.z(), type);
        idleEpoch = BlockTicks.NO_EPOCH;
    }

    int count(long key) {
        Cells c = chunks.get(key);
        return c == null ? 0 : c.size;
    }

    /** 그 청크의 칸을 넣은 순서로. trigger 는 저장본에 적을 시각이다. */
    List<BlockTicks.Scheduled> cells(int chunkX, int chunkZ, long trigger) {
        Cells c = chunks.get(ChunkPredicateMemo.chunkKey(chunkX, chunkZ));
        if (c == null) return List.of();
        List<BlockTicks.Scheduled> out = new ArrayList<>(c.size);
        for (int i = 0; i < c.size; i++) out.add(new BlockTicks.Scheduled(c.pos(i).asLong(), c.type(i), trigger, 0, i));
        return out;
    }

    void removeChunk(int chunkX, int chunkZ) { chunks.remove(ChunkPredicateMemo.chunkKey(chunkX, chunkZ)); }

    /**
     * range(청크 키, null 이면 모두)가 참인 청크의 칸을 모두 흘린다. 먼저 넣은 청크부터 묻는다. rangeEpoch 은 range 의 세대
     * ({@link BlockTicks#tick(long, int, LongPredicate, long, BlockTicks.Ticker)}).
     */
    void run(LongPredicate range, long rangeEpoch, BlockTicks.Ticker ticker) {
        if (rangeEpoch != BlockTicks.NO_EPOCH && rangeEpoch == idleEpoch) return;
        List<Cells> todo = new ArrayList<>(chunks.size());
        chunks.forEachValue(todo::add);
        todo.sort((a, b) -> a.order != b.order ? Long.compare(a.order, b.order) : Long.compare(a.key, b.key));
        if (range != null) todo.removeIf(c -> !range.test(c.key));
        idleEpoch = todo.isEmpty() ? rangeEpoch : BlockTicks.NO_EPOCH;   // 나눠 흘리는 중이면 다음 틱에 이어서
        for (Cells c : todo) {
            chunks.remove(c.key);
            for (int i = 0; i < c.size; i++) ticker.tick(c.pos(i), c.type(i));
        }
    }

    /** 조건에 맞는 청크를 target 으로 옮긴다(region 합치기·나누기). */
    void moveTo(PostFluidCells target, LongPredicate chunkFilter) {
        List<Cells> moving = new ArrayList<>();
        chunks.forEachValue(c -> { if (chunkFilter.test(c.key)) moving.add(c); });
        for (Cells c : moving) {
            chunks.remove(c.key);
            Cells existing = target.chunks.get(c.key);
            if (existing == null) target.chunks.put(c.key, c);
            else for (int i = 0; i < c.size; i++) {
                Pos p = c.pos(i);
                existing.add(p.x(), p.y(), p.z(), c.type(i));
            }
        }
        target.idleEpoch = BlockTicks.NO_EPOCH;
        target.nextOrder = Math.max(target.nextOrder, nextOrder);
    }
}

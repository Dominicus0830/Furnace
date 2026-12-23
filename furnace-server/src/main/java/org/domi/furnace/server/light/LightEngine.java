// 바닐라 LightEngine(블록빛·하늘빛 공통): 칸 검사 대기열 → 감소 전파 → 증가 전파. 큐 항목은 (칸, 플래그)이며
// 플래그는 하위 4비트가 밝기, 비트 4..9 가 방향별 전파 여부, 비트 10 이 "빈 모양에서 왔다", 비트 11 이 "발광에서 시작"이다.
package org.domi.furnace.server.light;

import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.level.lighting.LightEngine")
public abstract class LightEngine {
    public static final int DOWN = 0, UP = 1, NORTH = 2, SOUTH = 3, WEST = 4, EAST = 5;
    protected static final int[] DX = {0, 0, 0, 0, -1, 1}, DY = {-1, 1, 0, 0, 0, 0}, DZ = {0, 0, -1, 1, 0, 0};

    static final long ALL_DIRS = 1008L, EMPTY_SHAPE_FLAG = 1024L, FROM_EMISSION_FLAG = 2048L;

    // ------------------------------------------------------------------ 큐 항목 플래그(LightEngine.QueueEntry)

    static long decreaseAllDirections(int level) { return withLevel(ALL_DIRS, level); }

    static long decreaseSkipOneDirection(int level, int dir) { return withLevel(ALL_DIRS & ~(1L << dir + 4), level); }

    static long increaseLightFromEmission(int level, boolean isEmptyShape) {
        long f = ALL_DIRS | FROM_EMISSION_FLAG;
        if (isEmptyShape) f |= EMPTY_SHAPE_FLAG;
        return withLevel(f, level);
    }

    static long increaseSkipOneDirection(int level, boolean isEmptyShape, int dir) {
        long f = ALL_DIRS & ~(1L << dir + 4);
        if (isEmptyShape) f |= EMPTY_SHAPE_FLAG;
        return withLevel(f, level);
    }

    static long increaseOnlyOneDirection(int level, boolean isEmptyShape, int dir) {
        long f = 0L;
        if (isEmptyShape) f |= EMPTY_SHAPE_FLAG;
        f |= 1L << dir + 4;
        return withLevel(f, level);
    }

    static long increaseSkySourceInDirections(boolean down, boolean north, boolean south, boolean west, boolean east) {
        long f = withLevel(0L, 15);
        if (down) f |= 1L << DOWN + 4;
        if (north) f |= 1L << NORTH + 4;
        if (south) f |= 1L << SOUTH + 4;
        if (west) f |= 1L << WEST + 4;
        if (east) f |= 1L << EAST + 4;
        return f;
    }

    static int fromLevel(long f) { return (int) (f & 15L); }

    static boolean isFromEmptyShape(long f) { return (f & EMPTY_SHAPE_FLAG) != 0L; }

    static boolean isIncreaseFromEmission(long f) { return (f & FROM_EMISSION_FLAG) != 0L; }

    static boolean shouldPropagateInDirection(long f, int dir) { return (f & 1L << dir + 4) != 0L; }

    private static long withLevel(long f, int level) { return f & -16L | level & 15L; }

    protected static final long CHECK_NODE = decreaseAllDirections(1);

    // ------------------------------------------------------------------ 칸 좌표 묶기(BlockPos.asLong)

    public static long pack(int x, int y, int z) { return ((long) x & 0x3FFFFFF) << 38 | ((long) z & 0x3FFFFFF) << 12 | y & 0xFFF; }

    public static int px(long p) { return (int) (p >> 38); }

    public static int py(long p) { return (int) (p << 52 >> 52); }

    public static int pz(long p) { return (int) (p << 26 >> 38); }

    // ------------------------------------------------------------------ 상태

    protected final LightWorld world;
    /** 검사할 칸(넣은 순서 유지, 중복 없음). */
    private final PosLinkedSet checks = new PosLinkedSet();
    protected final LongQueue increase = new LongQueue(), decrease = new LongQueue();

    /** 이 세계 청크의 빛 틀이 담는 블록 y 범위 [lightMinY, lightMaxY)와 원천 없음 값({@link ChunkLight#noBlocker}). */
    protected final int lightMinY, lightMaxY, noBlocker;

    protected LightEngine(LightWorld world) {
        this.world = world;
        int min = ChunkLight.frameMinSection(world.minY(), world.maxY());
        this.lightMinY = min * 16;
        this.lightMaxY = (min + ChunkLight.frameSections(world.minY(), world.maxY())) * 16;
        this.noBlocker = lightMinY + 15;
    }

    /** 이 엔진의 층(읽기용 — 공유 상수일 수 있다). */
    protected abstract byte[] layer(ChunkLight cl, int section);

    /** 이 엔진의 층(쓰기용 — 공유면 복사). */
    protected abstract byte[] writableLayer(ChunkLight cl, int section);

    protected abstract boolean isSky();

    /** 그 칸(청크 빛 cl)의 밝기를 쓰고 바뀐 것을 알린다. */
    protected final void setLevel(ChunkLight cl, int x, int y, int z, int v) {
        ChunkLight.set(writableLayer(cl, cl.sectionIndex(y)), x, y, z, v);
        world.lightChanged(x, y, z, isSky());
    }

    protected static int opacity(int state) { return Math.max(1, LightTables.lightBlock(state)); }

    protected boolean shapeOccludes(int fromState, int toState, int dir) { return LightTables.shapeOccludes(fromState, toState, dir); }

    public void checkBlock(long pos) { checks.add(pos); }

    /**
     * 아직 처리하지 않은 칸 검사 중 {@code sel} 에 맞는 것을 순서를 지켜 target 으로 옮긴다(region 합치기·나누기 — 틱 사이에 놓인 블록의 검사가
     * 사라지지 않게). 증가·감소 대기열은 runUpdates 안에서만 차므로 옮길 것이 없다.
     */
    void moveChecksTo(LightEngine target, java.util.function.LongPredicate sel) {
        if (checks.isEmpty()) return;
        // 모두 꺼내 순서대로 나눈다 — 남는 것도 옮기는 것도 넣은 순서 그대로(LinkedHashSet 반복자 제거와 같은 결과)
        for (long p : checks.drain()) {
            if (sel.test(p)) target.checks.add(p);
            else checks.add(p);
        }
    }

    void forEachCheck(java.util.function.LongConsumer c) { checks.forEach(c); }

    boolean hasChecks() { return !checks.isEmpty(); }

    /** 검사를 넣은 순서로 보다가 stop 이 참이면 멈춘다. 멈췄으면 true. */
    boolean forEachCheckUntil(java.util.function.LongPredicate stop) {
        boolean[] hit = {false};
        checks.forEach(p -> {
            if (!hit[0] && stop.test(p)) hit[0] = true;
        });
        return hit[0];
    }

    public boolean hasWork() { return !checks.isEmpty() || !increase.isEmpty() || !decrease.isEmpty(); }

    /** runLightUpdates: 검사 → 감소 전파 → 증가 전파. */
    public int runUpdates() {
        if (!checks.isEmpty()) {
            long[] order = checks.drain();   // 옛 toArray → checkNode → clear 와 같은 순서(checkNode 는 검사를 더 넣지 않는다)
            for (long p : order) checkNode(p);
        }
        int n = 0;
        while (!decrease.isEmpty()) {
            long pos = decrease.dequeue(), flags = decrease.dequeue();
            propagateDecrease(pos, flags);
            n++;
        }
        while (!increase.isEmpty()) {
            propagateIncrease(increase.dequeue(), increase.dequeue());
            n++;
        }
        return n;
    }

    /**
     * 이웃 청크가 새로 켜질 때: 이미 있는 이쪽 가장자리 칸의 빛을 그 방향으로 한 번 밀어 넣는다(바닐라는 나중에 같은 고정점에 이른다).
     * 건너편 칸이 이미 level-1 이상이면 전파가 아무것도 바꾸지 못하므로(propagateIncrease 의 첫 검사) 넣지 않는다 — 결과는 같다.
     */
    public void pushEdge(int cx, int cz, int towardDir) {
        ChunkLight cl = world.light(cx, cz);
        if (cl == null) return;
        int ncx = cx + DX[towardDir], ncz = cz + DZ[towardDir];
        ChunkLight other = world.light(ncx, ncz);
        if (other == null) return;   // 건너편 청크가 없으면 번질 곳이 없다
        int fixedX = towardDir == WEST ? 0 : towardDir == EAST ? 15 : -1, fixedZ = towardDir == NORTH ? 0 : towardDir == SOUTH ? 15 : -1;
        for (int i = 0; i < 16; i++) {
            int lx = fixedX >= 0 ? fixedX : i, lz = fixedZ >= 0 ? fixedZ : i;
            int nlx = towardDir == WEST ? 15 : towardDir == EAST ? 0 : lx, nlz = towardDir == NORTH ? 15 : towardDir == SOUTH ? 0 : lz;
            for (int sec = 0; sec < cl.sections; sec++) {
                byte[] layer = layer(cl, sec), nlayer = layer(other, sec);
                // 내 층이 모두 0(넣을 칸 없음)이거나 건너편 층이 모두 15(lvl - 1 <= 15)면 이 구역은 아래 칸마다 continue 뿐이다 — 통째로 건너뛴다
                if (ChunkLight.isKnownZero(layer) || ChunkLight.isKnownFull(nlayer)) continue;
                for (int ly = 0; ly < 16; ly++) {
                    int idx = ly << 8 | lz << 4 | lx, nidx = ly << 8 | nlz << 4 | nlx;
                    int b = layer[idx >> 1];
                    int lvl = (idx & 1) == 0 ? b & 15 : b >> 4 & 15;
                    if (lvl <= 1) continue;
                    int nb = nlayer[nidx >> 1];
                    int nl = (nidx & 1) == 0 ? nb & 15 : nb >> 4 & 15;
                    if (lvl - 1 <= nl) continue;
                    int y = lightMinY + sec * 16 + ly;
                    enqueueIncrease(pack(cx * 16 + lx, y, cz * 16 + lz), increaseOnlyOneDirection(lvl, false, towardDir));
                }
            }
        }
    }

    protected void enqueueDecrease(long pos, long flags) {
        decrease.enqueue(pos);
        decrease.enqueue(flags);
    }

    protected void enqueueIncrease(long pos, long flags) {
        increase.enqueue(pos);
        increase.enqueue(flags);
    }

    protected abstract void checkNode(long pos);

    // 전파는 칸마다 이웃 여섯을 보는데 그 이웃은 거의 늘 같은 청크다 — 청크 빛은 자기 칸 것을 한 번만 찾고 청크를 넘을 때만 다시 찾는다.

    /** 이웃 칸 (nx, nz) 의 청크 빛: 자기 칸의 청크(home = cx, cz)와 같으면 다시 찾지 않는다. 안 올라왔으면 null. */
    protected final ChunkLight lightNear(ChunkLight home, int cx, int cz, int nx, int nz) {
        int ncx = nx >> 4, ncz = nz >> 4;
        return ncx == cx && ncz == cz ? home : world.light(ncx, ncz);
    }

    /** 블록빛·하늘빛 공통(두 바닐라 엔진의 propagateIncrease 가 같다): 저장된 밝기가 대기열에 넣은 때와 같을 때만 번진다. */
    private void propagateIncrease(long pos, long flags) {
        int x = px(pos), y = py(pos), z = pz(pos), cx = x >> 4, cz = z >> 4;
        ChunkLight home = world.light(cx, cz);
        int stored = ChunkLight.get(layer(home, home.sectionIndex(y)), x, y, z), level = fromLevel(flags);
        if (isIncreaseFromEmission(flags) && stored < level) {
            setLevel(home, x, y, z, level);
            stored = level;
        }
        if (stored != level) return;
        int from = -1;
        for (int dir = 0; dir < 6; dir++) {
            if (!shouldPropagateInDirection(flags, dir)) continue;
            int nx = x + DX[dir], ny = y + DY[dir], nz = z + DZ[dir];
            if (ny < lightMinY || ny >= lightMaxY) continue;
            ChunkLight cl = lightNear(home, cx, cz, nx, nz);
            if (cl == null) continue;
            int nl = ChunkLight.get(layer(cl, cl.sectionIndex(ny)), nx, ny, nz);
            if (level - 1 <= nl) continue;
            int ns = world.state(nx, ny, nz);
            int cand = level - opacity(ns);
            if (cand <= nl) continue;
            if (from < 0) from = isFromEmptyShape(flags) ? 0 : world.state(x, y, z);
            if (!shapeOccludes(from, ns, dir)) {
                setLevel(cl, nx, ny, nz, cand);
                if (cand > 1) enqueueIncrease(pack(nx, ny, nz), increaseSkipOneDirection(cand, LightTables.isEmptyShape(ns), dir ^ 1));
            }
        }
    }

    protected abstract void propagateDecrease(long pos, long flags);

    /** 단순한 long 큐(길이는 2의 거듭제곱 — 나머지 대신 마스크). */
    public static final class LongQueue {
        private long[] a = new long[1024];
        private int head, size;

        public boolean isEmpty() { return size == 0; }

        public void enqueue(long v) {
            if (size == a.length) {
                long[] n = new long[a.length * 2];
                int mask = a.length - 1;
                for (int i = 0; i < size; i++) n[i] = a[(head + i) & mask];
                a = n;
                head = 0;
            }
            a[(head + size) & (a.length - 1)] = v;
            size++;
        }

        public long dequeue() {
            long v = a[head];
            head = (head + 1) & (a.length - 1);
            size--;
            return v;
        }
    }

    /**
     * 넣은 순서를 지키는 칸 좌표({@link #pack}) 집합(중복 무시): 순서 배열 + 구역(16³)마다 비트판. 한꺼번에 바뀌는 칸은 거의 늘 방금 넣은 칸과 같은
     * 구역이라 마지막 구역의 비트만 본다 — 칸마다 큰 해시표의 흩어진 자리를 읽으면 수십만 칸에서 캐시 빗나감이 블록 쓰기보다 비싸다.
     */
    static final class PosLinkedSet {
        private static final long LOCAL = 15L << 38 | 15L << 12 | 15L;
        private static final long EMPTY = -1L;   // 구역 키는 LOCAL 비트가 늘 0 이라 겹치지 않는다
        private static final int KEEP = 64;   // 비운 뒤에도 남겨 다시 쓰는 비트판 수

        private long[] keys = newKeys(16);
        private long[][] bits = new long[16][];
        private int sections;
        private long lastKey = EMPTY;
        private long[] lastBits;
        private final long[][] spare = new long[KEEP][];
        private int spares;
        private long[] order = new long[64];
        private int size;

        private static long[] newKeys(int n) {
            long[] t = new long[n];
            java.util.Arrays.fill(t, EMPTY);
            return t;
        }

        boolean isEmpty() { return size == 0; }

        int size() { return size; }

        private static int mix(long k) {
            long h = k * 0x9E3779B97F4A7C15L;
            return (int) (h ^ h >>> 32);
        }

        /** 새로 넣었으면 true. */
        boolean add(long k) {
            long key = k & ~LOCAL;
            long[] b = key == lastKey ? lastBits : section(key);
            int local = (int) (k >> 38 & 15) << 8 | (int) (k >> 12 & 15) << 4 | (int) k & 15;
            long bit = 1L << local;
            if ((b[local >> 6] & bit) != 0) return false;
            b[local >> 6] |= bit;
            if (size == order.length) order = java.util.Arrays.copyOf(order, size * 2);
            order[size++] = k;
            return true;
        }

        private long[] section(long key) {
            int mask = keys.length - 1, i = mix(key) & mask;
            while (keys[i] != EMPTY && keys[i] != key) i = i + 1 & mask;
            if (keys[i] == EMPTY) {
                keys[i] = key;
                bits[i] = spares > 0 ? spare[--spares] : new long[64];
                lastBits = bits[i];
                if (++sections * 2 > keys.length) rehash();
            } else {
                lastBits = bits[i];
            }
            lastKey = key;
            return lastBits;
        }

        private void rehash() {
            long[] ok = keys;
            long[][] ob = bits;
            int n = ok.length * 2, mask = n - 1;
            keys = newKeys(n);
            bits = new long[n][];
            for (int j = 0; j < ok.length; j++) {
                if (ok[j] == EMPTY) continue;
                int i = mix(ok[j]) & mask;
                while (keys[i] != EMPTY) i = i + 1 & mask;
                keys[i] = ok[j];
                bits[i] = ob[j];
            }
        }

        /** 넣은 순서대로 본다(비우지 않는다). */
        void forEach(java.util.function.LongConsumer c) {
            for (int n = 0; n < size; n++) c.accept(order[n]);
        }

        /** 넣은 순서대로 꺼내고 비운다. 커진 배열은 돌려놓는다. */
        long[] drain() {
            long[] out = java.util.Arrays.copyOf(order, size);
            for (int i = 0; i < keys.length && spares < KEEP; i++) {
                if (bits[i] == null) continue;
                java.util.Arrays.fill(bits[i], 0L);
                spare[spares++] = bits[i];
            }
            if (keys.length > 128) {
                keys = newKeys(16);
                bits = new long[16][];
            } else {
                java.util.Arrays.fill(keys, EMPTY);
                java.util.Arrays.fill(bits, null);
            }
            if (order.length > 4096) order = new long[64];
            sections = 0;
            size = 0;
            lastKey = EMPTY;
            lastBits = null;
            return out;
        }
    }
}

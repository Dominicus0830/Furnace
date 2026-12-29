// 섹션 블록/바이옴용 3-tier(single/indirect/direct) palette 저장소. 값은 int stateId/biomeId 직접.
package org.domi.furnace.server.world;

import java.util.Arrays;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.chunk.PalettedContainer")
final class PaletteStorage implements org.domi.furnace.api.internal.ChunkInternals.PackedStates {

    private final int size;
    private final int minIndirect;
    private final int maxIndirect;
    // 직접 저장 비트 수. 값이 안 들어가면 늘린다(시작 뒤 늦게 붙은 바이옴 번호 — RegistrySet 늦은 꼬리).
    private int directBits;
    private int bits;
    private int[] palette;
    private int paletteSize;
    private int singleValue;
    /** 칸 저장소. 간접·직접 저장인데 null 이면 {@link #packed} 에 압축돼 있다 — {@link #cells} 로 읽는다. */
    private BitStorage storage;
    /** 지금 칸과 같은 내용의 압축본(ColdPack), 없으면 null. 칸이 바뀌면 버린다. */
    private byte[] packed;
    // 값→팔레트 인덱스 역맵(열린 주소법, 큰 팔레트에서만). lookupVals 는 (인덱스+1), 0 은 빈칸. 팔레트 순서(첫 등장 순)는 그대로다.
    private static final int LINEAR_MAX = 16;
    private int[] lookupKeys;
    private int[] lookupVals;

    PaletteStorage(int size, int minIndirect, int maxIndirect, int directBits, int initialValue) {
        this.size = size;
        this.minIndirect = minIndirect;
        this.maxIndirect = maxIndirect;
        this.directBits = directBits;
        this.bits = 0;
        this.singleValue = initialValue;
    }

    /** 칸 저장소(압축돼 있으면 푼다). 아무 스레드. */
    private BitStorage cells() {
        BitStorage s = storage;
        return s != null ? s : unfreeze();
    }

    /** 여럿이 함께 풀어도 하나만 끼운다 — 늦게 푼 사본이 주인이 이미 고친 저장소를 덮지 않게. */
    private synchronized BitStorage unfreeze() {
        BitStorage s = storage;
        if (s == null) storage = s = BitStorage.wrap(bits, size, ColdPack.unpackLongs(packed, BitStorage.longs(bits, size)));
        return s;
    }

    /**
     * 칸 저장소를 압축본만 남기고 놓는다(주인 스레드 — 쓰는 중이 아닐 때). 읽거나 쓰면 다시 풀린다. 앞서 푼 뒤로 안 바뀌었으면 압축을 다시 하지 않는다.
     */
    synchronized void freeze() {
        BitStorage s = storage;
        if (s == null) return;
        if (packed == null) packed = ColdPack.pack(s.data());
        if (!ColdPack.incompressible(packed)) storage = null;
    }

    /** 풀려 있으면 압축본을 놓는다 — 쓰이는 청크가 둘 다 들고 있지 않게. 주인 스레드. */
    synchronized void dropPacked() { if (storage != null) packed = null; }

    /** 압축돼 있는가(시험·측정용). */
    boolean frozen() { return bits != 0 && storage == null; }

    int get(int index) {
        if (bits == 0) return singleValue;
        int raw = cells().get(index);
        return palette == null ? raw : palette[raw];
    }

    /**
     * 바닐라 PalettedContainer.maybeHas: 조건을 만족하는 값이 있을 수도 있는가. 단일값·간접 팔레트는 팔레트 항목만 보고(지금은 안 쓰이는
     * 옛 항목이 남아 있으면 true 일 수 있다), 직접 저장은 늘 true. false 면 그런 칸은 확실히 없다.
     */
    boolean maybeHas(java.util.function.IntPredicate p) {
        if (bits == 0) return p.test(singleValue);
        if (palette == null) return true;
        for (int i = 0; i < paletteSize; i++) if (p.test(palette[i])) return true;
        return false;
    }

    /** 단일값 상태면 그 값, 아니면 none. */
    int singleValueOr(int none) {
        return bits == 0 ? singleValue : none;
    }

    void set(int index, int value) {
        if (bits == 0) {
            if (value == singleValue) return;
            growFromSingle();
        }
        int id = idFor(value);   // idFor가 resize 시 this.storage를 교체하므로 id 먼저 계산 후 set
        cells().set(index, id);
        if (packed != null) packed = null;
    }

    /** 모든 칸을 이 값으로 — 배열 없이 한 값만 든다. */
    void fill(int value) { initSingle(value); }

    void load(int[] src, int offset) {
        int[] cell = CELL.get(), dv = DISTINCT.get();
        int distinct = indexCells(src, offset, cell, dv);
        if (distinct == 1) {
            initSingle(src[offset]);
        } else if (distinct > 0) {
            initIndexed(distinct, dv, cell);
        } else {
            int max = 0;
            for (int i = 0; i < size; i++) max |= src[offset + i];
            fitDirect(max);
            initDirect();
            for (int i = 0; i < size; i++) storage.set(i, src[offset + i]);
        }
    }

    private void initSingle(int value) {
        bits = 0;
        singleValue = value;
        palette = null;
        storage = null;
        packed = null;
        paletteSize = 0;
        lookupKeys = null;
        lookupVals = null;
    }

    /** 간접 팔레트: 첫 등장 순 값 dv[0..n) 과 칸마다의 번호로. n 은 2 이상이고 간접 비트 안에 든다. */
    private void initIndexed(int n, int[] dv, int[] cell) {
        initIndirect(Math.max(32 - Integer.numberOfLeadingZeros(n - 1), minIndirect));
        for (int j = 0; j < n; j++) {
            palette[j] = dv[j];
            if (lookupKeys != null) insert(dv[j], j);
        }
        paletteSize = n;
        storage.setAll(cell);
    }

    /**
     * {@code load(펼친 배열)} 과 똑같은 상태(팔레트 첫 등장 순·비트 수·역맵)를, 팔레트 값과 칸별 팔레트 인덱스(디스크 NBT 꼴)에서 바로 만든다.
     * 칸마다 값 해시를 두 번(서로 다른 값 세기 + idFor) 타던 것을 인덱스 배열 조회로 바꾼다. 팔레트 값이 겹쳐도(모르는 이름 → 공기 둘) 하나로 합친다.
     * 인덱스가 팔레트 밖이면 예전 경로처럼 ArrayIndexOutOfBoundsException. 반환: 공기가 아닌 칸 수.
     */
    int loadIndexed(int[] vals, BitStorage idx) {
        int[] remap = new int[vals.length];
        Arrays.fill(remap, -1);
        int[] cell = CELL.get();
        int[] dv = DISTINCT.get();
        int[] count = COUNT.get();
        int n = 0;
        for (int i = 0; i < size; i++) {
            int k = idx.get(i);
            int r = remap[k];
            if (r < 0) {
                int v = vals[k];
                for (int j = 0; j < n; j++) if (dv[j] == v) { r = j; break; }
                if (r < 0) { count[n] = 0; dv[n] = v; r = n++; }
                remap[k] = r;
            }
            count[r]++;
            cell[i] = r;
        }
        int nonAir = 0;
        for (int j = 0; j < n; j++) if (!ChunkSection.isAir(dv[j])) nonAir += count[j];
        if (n == 1) {
            initSingle(dv[0]);
        } else if (n <= 1 << maxIndirect) {
            initIndexed(n, dv, cell);
        } else {
            int max = 0;
            for (int j = 0; j < n; j++) max |= dv[j];
            fitDirect(max);
            initDirect();
            for (int i = 0; i < size; i++) storage.set(i, dv[cell[i]]);
        }
        return nonAir;
    }

    // load·loadIndexed 작업 배열(스레드마다 하나, 재진입 없음). 크기는 칸 수 4096 상한.
    private static final ThreadLocal<int[]> CELL = ThreadLocal.withInitial(() -> new int[4096]);
    private static final ThreadLocal<int[]> DISTINCT = ThreadLocal.withInitial(() -> new int[4096]);
    private static final ThreadLocal<int[]> COUNT = ThreadLocal.withInitial(() -> new int[4096]);

    int[] unpack() {
        int[] out = new int[size];
        if (bits == 0) {
            Arrays.fill(out, singleValue);
        } else if (palette == null) {
            BitStorage s = cells();
            for (int i = 0; i < size; i++) out[i] = s.get(i);
        } else {
            BitStorage s = cells();
            for (int i = 0; i < size; i++) out[i] = palette[s.get(i)];
        }
        return out;
    }

    /**
     * T-015: 펼치지 않고 첫 등장 순 색인을 out 에 채운다. 직접 저장(팔레트 없음)이면 false — 호출 측이 {@link #unpack} 경로로 간다.
     * 읽기만 한다(스냅샷 읽기 사본에서 부른다).
     */
    boolean indexFirstSeen(FirstSeenIndex out) {
        if (bits == 0) {
            out.single(singleValue, size);
            return true;
        }
        if (palette == null) return false;
        out.indirect(palette, cells().data(), bits, size);
        return true;
    }

    /**
     * 엑스레이 막기: 상태별 표 solid·hide 를 칸별 비트(칸 번호 i → long i/64 의 비트 i%64)로 편다. 팔레트 항목만 표에서 찾고 칸은 번호로 훑는다.
     * hide 인 칸이 있으면 true. codes 는 작업 배열(256). 블록 섹션(4096칸) 전용, 읽기만 한다.
     */
    boolean classify(boolean[] solid, boolean[] hide, byte[] codes, long[] solidOut, long[] hideOut) {
        int all = -1;   // 모든 칸이 같은 답이면 그 답
        if (bits == 0) {
            all = (solid[singleValue] ? 1 : 0) | (hide[singleValue] ? 2 : 0);
        } else if (palette != null) {
            int or = 0, and = 3;
            for (int i = 0; i < paletteSize; i++) {
                int c = (solid[palette[i]] ? 1 : 0) | (hide[palette[i]] ? 2 : 0);
                codes[i] = (byte) c;
                or |= c;
                and &= c;
            }
            if (or == and) all = or;
        }
        if (all >= 0) {
            Arrays.fill(solidOut, (all & 1) != 0 ? -1L : 0L);
            Arrays.fill(hideOut, (all & 2) != 0 ? -1L : 0L);
            return (all & 2) != 0;
        }
        long[] data = cells().data();
        int perLong = 64 / bits, left = 0;
        long mask = (1L << bits) - 1, word = 0, any = 0;
        int at = 0;
        for (int w = 0; w < 64; w++) {
            long so = 0, hi = 0;
            for (int b = 0; b < 64; b++) {
                if (left == 0) {
                    word = data[at++];
                    left = perLong;
                }
                int raw = (int) (word & mask);
                word >>>= bits;
                left--;
                int c = palette != null ? codes[raw] : (solid[raw] ? 1 : 0) | (hide[raw] ? 2 : 0);
                so |= (long) (c & 1) << b;
                hi |= (long) (c >> 1) << b;
            }
            solidOut[w] = so;
            hideOut[w] = hi;
            any |= hi;
        }
        return any != 0;
    }

    /**
     * 엑스레이 막기: 맨 바깥 겹 한 면(AntiXray 의 면 번호)의 막힘 비트를 out[at..at+4) 에 쓴다 — 칸 번호는 y*16 + (서·동 면은 z, 북·남 면은 x).
     * 블록 섹션 전용, 읽기만 한다.
     */
    void face(boolean[] solid, int side, long[] out, int at) {
        long solidIds = 0;   // 팔레트 번호별 막힘(64 넘는 팔레트는 표에서 바로)
        boolean table = palette == null || paletteSize > 64;
        if (bits == 0) {
            if (solid[singleValue]) Arrays.fill(out, at, at + 4, -1L);
            return;
        }
        if (!table) {
            for (int i = 0; i < paletteSize; i++) if (solid[palette[i]]) solidIds |= 1L << i;
            if (solidIds == 0) return;
            if (solidIds == (paletteSize == 64 ? -1L : (1L << paletteSize) - 1)) {
                Arrays.fill(out, at, at + 4, -1L);
                return;
            }
        }
        BitStorage s = cells();
        int step = side < AntiXray.NORTH ? 16 : 1, start = side == AntiXray.EAST ? 15 : side == AntiXray.SOUTH ? 240 : 0;
        for (int q = 0; q < 4; q++) {
            long word = 0;
            for (int b = 0; b < 64; b++) {
                int raw = s.get((q << 2 | b >> 4) << 8 | start + (b & 15) * step);
                word |= (table ? solid[palette == null ? raw : palette[raw]] ? 1L : 0L : solidIds >>> raw & 1L) << b;
            }
            out[at + q] = word;
        }
    }

    private int idFor(int value) {
        if (palette == null) {
            if ((value >>> bits) != 0) widenDirect(value);
            return value;
        }
        if (lookupKeys == null) {
            for (int i = 0; i < paletteSize; i++) {
                if (palette[i] == value) return i;
            }
        } else {
            int found = lookup(value);
            if (found >= 0) return found;
        }
        if (paletteSize < palette.length) {
            palette[paletteSize] = value;
            if (lookupKeys != null) insert(value, paletteSize);
            return paletteSize++;
        }
        if (bits < maxIndirect) growTo(bits + 1);
        else growToDirect();
        return idFor(value);
    }

    private void growFromSingle() {
        int prev = singleValue;
        initIndirect(minIndirect);
        idFor(prev);
    }

    private void growTo(int newBits) {
        int[] oldPalette = palette;
        int oldPaletteSize = paletteSize;
        BitStorage old = cells();
        initIndirect(newBits);
        for (int i = 0; i < oldPaletteSize; i++) idFor(oldPalette[i]);
        for (int i = 0; i < size; i++) storage.set(i, old.get(i));
    }

    /** 직접 저장 비트 수를 value(여러 값의 OR 도 된다)가 들어가게 늘린다. 음수 값은 그대로 둔다(BitStorage 가 거른다). */
    private void fitDirect(int value) {
        int need = 32 - Integer.numberOfLeadingZeros(value);
        if (value > 0 && need > directBits) directBits = need;
    }

    /** 직접 저장 중 값이 안 들어가면 비트를 늘려 옮겨 담는다. */
    private void widenDirect(int value) {
        int oldDirect = directBits;
        fitDirect(value);
        if (directBits == oldDirect) return;
        BitStorage old = cells();
        initDirect();
        for (int i = 0; i < size; i++) storage.set(i, old.get(i));
    }

    private void growToDirect() {
        int[] oldPalette = palette;
        BitStorage old = cells();
        int max = 0;
        for (int i = 0; i < paletteSize; i++) max |= oldPalette[i];
        fitDirect(max);
        initDirect();
        for (int i = 0; i < size; i++) storage.set(i, oldPalette[old.get(i)]);
    }

    private void initIndirect(int newBits) {
        this.bits = newBits;
        this.palette = new int[1 << newBits];
        this.paletteSize = 0;
        this.storage = new BitStorage(newBits, size);
        this.packed = null;
        if (palette.length > LINEAR_MAX) {
            lookupKeys = new int[palette.length * 2];
            lookupVals = new int[palette.length * 2];
        } else {
            lookupKeys = null;
            lookupVals = null;
        }
    }

    private static int slot(int value, int mask) {
        int h = value * 0x9E3779B9;
        return (h ^ (h >>> 16)) & mask;
    }

    private int lookup(int value) {
        int mask = lookupKeys.length - 1;
        for (int i = slot(value, mask); ; i = (i + 1) & mask) {
            int v = lookupVals[i];
            if (v == 0) return -1;
            if (lookupKeys[i] == value) return v - 1;
        }
    }

    private void insert(int value, int id) {
        int mask = lookupKeys.length - 1;
        int i = slot(value, mask);
        while (lookupVals[i] != 0) i = (i + 1) & mask;
        lookupKeys[i] = value;
        lookupVals[i] = id + 1;
    }

    private void initDirect() {
        this.bits = directBits;
        this.palette = null;
        this.paletteSize = 0;
        this.storage = new BitStorage(directBits, size);
        this.packed = null;
        this.lookupKeys = null;
        this.lookupVals = null;
    }

    /** 압축돼 있으면 압축본(고치지 않는 배열)을 함께 가리킨다 — 사본이 읽거나 쓸 때 자기 몫을 푼다. */
    private void copyCellsTo(PaletteStorage c) {
        byte[] p = packed;
        BitStorage s = storage;
        if (bits == 0) return;
        if (s == null && p != null) c.packed = p;
        else c.storage = cells().copy();
    }

    /** 독립된 backing 배열을 가진 깊은 복사본(pristine 청크 캐시용, ChunkPipeline 참조). */
    PaletteStorage copy() {
        PaletteStorage c = new PaletteStorage(size, minIndirect, maxIndirect, directBits, singleValue);
        c.bits = bits;
        c.palette = palette == null ? null : palette.clone();
        c.paletteSize = paletteSize;
        copyCellsTo(c);
        c.lookupKeys = lookupKeys == null ? null : lookupKeys.clone();
        c.lookupVals = lookupVals == null ? null : lookupVals.clone();
        return c;
    }

    /**
     * 읽기 전용 사본(C-5): 팔레트·비트 저장소만 복사하고 역맵은 비운다. {@link #get}·{@link #unpack} 만 부른다 —
     * set·load 를 부르면 역맵이 없는 큰 팔레트에서 선형 탐색으로 떨어질 뿐 결과는 같지만, 스냅샷은 고치지 않는다.
     */
    PaletteStorage readCopy() {
        PaletteStorage c = new PaletteStorage(size, minIndirect, maxIndirect, directBits, singleValue);
        c.bits = bits;
        c.palette = palette == null ? null : palette.clone();
        c.paletteSize = paletteSize;
        copyCellsTo(c);
        return c;
    }

    // ---- T-209: 읽기 사본을 그대로 내보이는 PackedStates(호환 계층 PalettedContainer.data 실체화). 읽기 사본(readCopy)에서만 부른다.

    @Override
    public int bits() { return bits; }

    @Override
    public int paletteSize() { return bits == 0 ? 1 : palette == null ? -1 : paletteSize; }

    @Override
    public int paletteValue(int i) {
        if (i < 0 || i >= paletteSize()) throw new IndexOutOfBoundsException(i);
        return bits == 0 ? singleValue : palette[i];
    }

    @Override
    public long[] rawCopy() { return bits == 0 ? new long[0] : cells().data().clone(); }

    /**
     * 서로 다른 값을 첫 등장 순으로 dv 에, 칸마다의 번호를 cell 에 적는다. 돌려주는 값은 서로 다른 값 수, 간접 팔레트에 다 안 들어가면 0.
     * 이어진 칸은 대개 같은 값이라 앞 칸과 같으면 해시를 타지 않는다.
     */
    private int indexCells(int[] src, int offset, int[] cell, int[] dv) {
        int cap = 1 << maxIndirect;
        int[] keys = INDEX_KEYS.get(), ids = INDEX_IDS.get();   // ids 는 (번호 + 1), 0 은 빈칸
        Arrays.fill(ids, 0);
        int mask = ids.length - 1;
        int n = 0, last = 0;
        for (int i = 0; i < size; i++) {
            int v = src[offset + i];
            if (n == 0 || dv[last] != v) {
                int s = slot(v, mask);
                while (ids[s] != 0 && keys[s] != v) s = (s + 1) & mask;
                if (ids[s] == 0) {
                    if (n == cap) return 0;
                    keys[s] = v;
                    dv[n] = v;
                    ids[s] = ++n;
                }
                last = ids[s] - 1;
            }
            cell[i] = last;
        }
        return n;
    }

    // indexCells 의 해시(스레드마다 하나). 간접 팔레트는 256가지까지라 1024칸이면 넉넉하다.
    private static final ThreadLocal<int[]> INDEX_KEYS = ThreadLocal.withInitial(() -> new int[1024]);
    private static final ThreadLocal<int[]> INDEX_IDS = ThreadLocal.withInitial(() -> new int[1024]);
}

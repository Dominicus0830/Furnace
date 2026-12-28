// 청크 하나의 빛 데이터: 하늘빛·블록빛 섹션별 니블 배열(바닐라 DataLayer)과 열마다 하늘빛 원천 높이.
//
// 층 배열의 틀: 오버월드 높이(-64..320) 안에 드는 차원은 모두 같은 틀(아래 -5 섹션부터 26개)을 쓴다. 데이터 팩이 그 밖으로 넓힌 차원은
// 그 차원의 빛 섹션(위·아래 한 칸 포함)만큼의 틀을 쓴다. 첨자는 언제나 이 객체의 sectionIndex·minSection 이나 baseIndex 로 구한다.
//
// 층은 처음에 공유 상수 ZERO(모두 0)이고, 처음 쓸 때 복사한다(쓰기 시 복사 — T-012/O07-05). 모두 15 인 층은 FULL 을 공유한다.
// 메모리가 모자라면 층을 압축해 둔다(freeze): 길이가 2048 이 아닌 배열이 압축본(ColdPack)이고, 읽거나 쓸 때 그 층만 풀어 끼운다.
// 층 배열 칸을 바로 읽는 코드는 이 클래스 안에만 두고, 밖으로 내주는 층은 언제나 2048 바이트다.
// 공유 상수는 절대 고치지 않는다: 쓰기는 이 클래스의 writable*·set*·fill* 만 거치고, 밖에는 읽기용 층만 내준다(sky(i)·block(i)).
package org.domi.furnace.server.light;

import java.util.Arrays;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.world.ColdPack;

@VanillaPort("net.minecraft.world.level.chunk.DataLayer")
public final class ChunkLight {
    /** 기본 틀(오버월드 높이): 맨 아래 섹션과 섹션 수. */
    public static final int MIN_SECTION = -5, SECTIONS = 26;
    public static final int LAYER_BYTES = 2048;

    /** 모두 0 인 층(공유, 읽기 전용). */
    private static final byte[] ZERO = new byte[LAYER_BYTES];
    /** 모두 15 인 층(공유, 읽기 전용). */
    private static final byte[] FULL = new byte[LAYER_BYTES];
    static {
        Arrays.fill(FULL, (byte) 0xFF);
    }

    /** 이 틀의 맨 아래 섹션·섹션 수, 블록 y 범위 [minY, maxY). */
    public final int minSection, sections, minY, maxY;
    /** 열에서 막는 블록이 하나도 없을 때의 원천 값(월드 바닥 − 1). 바깥에는 Integer.MIN_VALUE(모든 높이가 원천)로 보인다. */
    public final int noBlocker;

    private final byte[][] sky;
    private final byte[][] block;
    /** 열(x + z*16)마다 가장 낮은 하늘빛 원천 y(그 y 이상은 모두 원천). 월드 높이(-2032..2032)라 short 에 든다. */
    public final short[] lowestSource;
    /** setLightEnabled — 켜진 청크만 빛이 있다. */
    public boolean lightEnabled;

    /**
     * 빛 작업용 쓰기 사본(T-064)이면 그 원본(보이는 쪽), 아니면 null. 사본의 층은 처음엔 원본 배열을 그대로 가리키고, 처음 쓸 때 복사한다
     * (바닐라 DataLayerStorageMap.copyDataLayer). 원본은 빛 작업이 도는 동안 아무도 고치지 않는다 — 게시 때 region 스레드가 바꿔 끼운다.
     */
    private final ChunkLight base;
    /**
     * 층마다의 표시. OWN: 사본이 바꿔 가진 층(복사했거나 FULL 로 바꿔 끼운 층). VIEW: 공개 스냅샷(T-205)이 그대로 쥔 층(보이는 쪽만) —
     * 더 고치지 않고 처음 쓸 때 복사한다(쓰기 시 복사). 스냅샷을 내지 않는 청크는 늘 0 이라 쓰기 길은 표시 검사 하나만 는다.
     */
    private final byte[] marks;
    private static final byte OWN_SKY = 1, OWN_BLOCK = 2, VIEW_SKY = 4, VIEW_BLOCK = 8;

    /** 기본 틀(오버월드 높이)의 빈 빛. */
    public ChunkLight() { this(MIN_SECTION, SECTIONS); }

    private ChunkLight(int minSection, int sections) {
        this.minSection = minSection;
        this.sections = sections;
        this.minY = minSection * 16;
        this.maxY = (minSection + sections) * 16;
        this.noBlocker = minY + 15;
        sky = new byte[sections][];
        block = new byte[sections][];
        marks = new byte[sections];
        lowestSource = new short[256];
        base = null;
        Arrays.fill(sky, ZERO);
        Arrays.fill(block, ZERO);
        Arrays.fill(lowestSource, (short) noBlocker);
    }

    /** 블록 높이 [minY, maxY) 인 차원의 빈 빛. */
    public static ChunkLight forHeight(int minY, int maxY) { return new ChunkLight(frameMinSection(minY, maxY), frameSections(minY, maxY)); }

    private static boolean standard(int minY, int maxY) { return minY >= (MIN_SECTION + 1) * 16 && maxY <= (MIN_SECTION + SECTIONS - 1) * 16; }

    /** 블록 높이 [minY, maxY) 인 차원이 쓰는 틀의 맨 아래 섹션. */
    public static int frameMinSection(int minY, int maxY) { return standard(minY, maxY) ? MIN_SECTION : (minY >> 4) - 1; }

    /** 블록 높이 [minY, maxY) 인 차원이 쓰는 틀의 섹션 수. */
    public static int frameSections(int minY, int maxY) { return standard(minY, maxY) ? SECTIONS : ((maxY - minY) >> 4) + 2; }

    /** 그 차원의 맨 아래 빛 섹션(월드 바닥 바로 아래)이 층 배열에서 앉는 자리. */
    public static int baseIndex(int minY, int maxY) { return (minY >> 4) - 1 - frameMinSection(minY, maxY); }

    private ChunkLight(ChunkLight base) {
        this.minSection = base.minSection;
        this.sections = base.sections;
        this.minY = base.minY;
        this.maxY = base.maxY;
        this.noBlocker = base.noBlocker;
        this.marks = new byte[sections];
        this.base = base;
        this.sky = base.sky.clone();
        this.block = base.block.clone();
        this.lowestSource = base.lowestSource.clone();
        this.lightEnabled = base.lightEnabled;
    }

    /** 빛 작업용 쓰기 사본: 층은 처음 쓸 때 복사하고, 원천 높이·켜짐은 사본이 따로 가진다. 원본을 가진 스레드에서 만든다. */
    public static ChunkLight writeCopyOf(ChunkLight visible) { return new ChunkLight(visible); }

    /** 쓰기 사본이 바꾼 것(바꾼 층·원천 높이·켜짐)을 원본에 넣는다 — 원본을 가진 스레드에서, 빛 작업이 끝난 뒤. */
    public void publishTo(ChunkLight visible) {
        for (int i = 0; i < sections; i++) {
            // 바꿔 끼운 층은 스냅샷이 쥔 것이 아니다
            if ((marks[i] & OWN_SKY) != 0) {
                visible.sky[i] = sky[i];
                visible.marks[i] &= ~VIEW_SKY;
            }
            if ((marks[i] & OWN_BLOCK) != 0) {
                visible.block[i] = block[i];
                visible.marks[i] &= ~VIEW_BLOCK;
            }
        }
        System.arraycopy(lowestSource, 0, visible.lowestSource, 0, 256);
        visible.lightEnabled = lightEnabled;
    }

    /**
     * 새로 계산한 빛(T-197 relight — 다른 곳에서 더 쓰지 않는 것)의 하늘빛·블록빛 층을 이 청크 것으로 갈아 끼운다. 원천 높이·켜짐은 그대로다.
     * 보이는 빛을 가진 스레드에서, 쓰기 사본이 도는 동안이 아닐 때(빛 작업이 쉴 때).
     */
    public void adoptLayersFrom(ChunkLight fresh) {
        assert base == null && fresh.base == null : "쓰기 사본에는 끼우지 않는다";
        System.arraycopy(fresh.sky, 0, sky, 0, sections);
        System.arraycopy(fresh.block, 0, block, 0, sections);
        for (int i = 0; i < sections; i++) marks[i] &= ~(VIEW_SKY | VIEW_BLOCK);
    }

    /** 새로 계산한 빛의 하늘빛 원천 높이를 이 청크 것으로 복사한다 — 계산에 쓴 블록이 지금 블록과 같을 때만(T-197 설치의 빠른 길). */
    public void adoptSourcesFrom(ChunkLight fresh) {
        System.arraycopy(fresh.lowestSource, 0, lowestSource, 0, lowestSource.length);
    }

    /** 이 사본의 원본(쓰기 사본이 아니면 null). */
    public ChunkLight base() { return base; }

    /**
     * 공개 스냅샷(T-205)에 지금 층을 복사 없이 넘긴다: sky·block(길이 sections)에 층 참조를 채우고, 넘긴 층은 이 청크가 더 고치지 않게 표시한다
     * (다음 쓰기가 복사한다). 이 청크를 가진 스레드에서, 보이는 빛에만(쓰기 사본 아님).
     */
    public void shareLayersWithView(byte[][] skyOut, byte[][] blockOut) {
        assert base == null : "쓰기 사본은 공개하지 않는다";
        for (int i = 0; i < sections; i++) {
            sky(i);   // 압축된 층은 풀어서 넘긴다
            block(i);
        }
        System.arraycopy(sky, 0, skyOut, 0, sections);
        System.arraycopy(block, 0, blockOut, 0, sections);
        for (int i = 0; i < sections; i++) {
            marks[i] = (byte) (marks[i] & ~(VIEW_SKY | VIEW_BLOCK) | (isShared(sky[i]) ? 0 : VIEW_SKY) | (isShared(block[i]) ? 0 : VIEW_BLOCK));
        }
    }

    /** 지금 층이 그 참조들과 모두 같은가(바뀐 층은 쓰기 때 복사돼 참조가 달라진다 — 같으면 내용도 같다). */
    public boolean sameLayers(byte[][] skyRefs, byte[][] blockRefs) {
        for (int i = 0; i < sections; i++) if (sky[i] != skyRefs[i] || block[i] != blockRefs[i]) return false;
        return true;
    }

    /**
     * 저장된 층으로 만든다(디스크 빛). null 이거나 길이가 2048 이 아닌 층은 0. 균일 층(모두 0·모두 15)은 공유 상수로 바꾸고, 나머지 배열은
     * 그대로 넘겨받는다(부르는 쪽은 넘긴 배열을 더 쓰지 않는다). 하늘빛 원천은 비어 있다 — 블록을 보고 따로 센다.
     */
    public static ChunkLight fromLayers(byte[][] skyLayers, byte[][] blockLayers) { return new ChunkLight().take(skyLayers, blockLayers); }

    /** {@link #fromLayers(byte[][], byte[][])} 의 다른 높이 판 — 배열은 그 높이의 틀({@link #frameSections})을 따른다. */
    public static ChunkLight fromLayers(int minY, int maxY, byte[][] skyLayers, byte[][] blockLayers) {
        return forHeight(minY, maxY).take(skyLayers, blockLayers);
    }

    private boolean foreign;

    /**
     * 다른 빛 엔진(Paper)이 쓴 층인가. 발광 블록 옆 칸이 드물게 바닐라보다 어둡게 저장돼 있어(용암 옆 발광 이끼 14 → 12) 올릴 때 발광 블록을 한 번
     * 다시 민다({@link LevelLight#respreadEmitters}).
     */
    public boolean foreign() { return foreign; }

    public void foreign(boolean v) { foreign = v; }

    private ChunkLight take(byte[][] skyLayers, byte[][] blockLayers) {
        ChunkLight l = this;
        for (int i = 0; i < sections; i++) {
            l.sky[i] = adopt(skyLayers == null ? null : skyLayers[i]);
            l.block[i] = adopt(blockLayers == null ? null : blockLayers[i]);
        }
        return l;
    }

    private static byte[] adopt(byte[] a) {
        if (a == null || a.length != LAYER_BYTES) return ZERO;
        byte[] u = uniform(a);
        return u != null ? u : a;
    }

    /** 모두 0 이면 ZERO, 모두 0xFF 면 FULL, 아니면 null. */
    private static byte[] uniform(byte[] a) {
        if (a == ZERO || a == FULL) return a;
        if (a.length != LAYER_BYTES) return null;   // 압축본
        byte first = a[0];
        if (first != 0 && first != (byte) 0xFF) return null;
        for (int i = 1; i < LAYER_BYTES; i++) if (a[i] != first) return null;
        return first == 0 ? ZERO : FULL;
    }

    /** 공유 상수(ZERO·FULL)인가 — 이 층은 고치면 안 된다. */
    public static boolean isShared(byte[] layer) { return layer == ZERO || layer == FULL; }

    /** 모두 0 이 확실한가(공유 ZERO). false 여도 모두 0 일 수 있다. */
    public static boolean isKnownZero(byte[] layer) { return layer == ZERO; }

    /** 모두 15 가 확실한가(공유 FULL). */
    public static boolean isKnownFull(byte[] layer) { return layer == FULL; }

    /** 모두 15 인 공유 층(고치지 말 것) — 저장된 층을 {@link #fromLayers} 로 넘길 때 쓴다. */
    public static byte[] fullLayer() { return FULL; }

    /** 읽기용 하늘빛 층(공유 상수일 수 있다 — 고치지 말 것). */
    public byte[] sky(int section) {
        byte[] l = sky[section];
        return l.length == LAYER_BYTES ? l : unfreeze(sky, section);
    }

    /** 읽기용 블록빛 층(공유 상수일 수 있다 — 고치지 말 것). */
    public byte[] block(int section) {
        byte[] l = block[section];
        return l.length == LAYER_BYTES ? l : unfreeze(block, section);
    }

    private static final java.lang.invoke.VarHandle LAYER = java.lang.invoke.MethodHandles.arrayElementVarHandle(byte[][].class);

    /** 압축된 층을 풀어 제자리에 끼운다. 그 사이 다른 스레드가 끼운(그리고 고쳤을 수 있는) 층은 덮지 않고 그것을 쓴다. */
    private static byte[] unfreeze(byte[][] layers, int section) {
        while (true) {
            byte[] l = (byte[]) LAYER.getVolatile(layers, section);
            if (l.length == LAYER_BYTES) return l;
            byte[] open = ColdPack.unpackBytes(l, LAYER_BYTES);
            if (LAYER.compareAndSet(layers, section, l, open)) return open;
        }
    }

    /** 압축된 층인가(주인 스레드 — 다른 스레드에는 순간의 값이다). */
    public boolean skyFrozen(int section) { return sky[section].length != LAYER_BYTES; }

    public boolean blockFrozen(int section) { return block[section].length != LAYER_BYTES; }

    /** 층의 새 사본. 압축된 층은 압축된 채 두고 사본만 푼다 — 저장·전송 스냅샷이 청크를 다시 부풀리지 않게. */
    public byte[] skyCopy(int section) { return copyOf(sky[section]); }

    public byte[] blockCopy(int section) { return copyOf(block[section]); }

    private static byte[] copyOf(byte[] l) { return l.length != LAYER_BYTES ? ColdPack.unpackBytes(l, LAYER_BYTES) : l.clone(); }

    /** 이 청크만 가진 층을 압축해 둔다. 스냅샷이 쥔 층은 압축해도 줄지 않으므로 둔다. 새로 압축한 층이 있으면 true. 주인 스레드. */
    public boolean freeze() {
        assert base == null : "쓰기 사본은 압축하지 않는다";
        boolean any = false;
        for (int i = 0; i < sections; i++) {
            if ((marks[i] & VIEW_SKY) == 0) any |= freeze(sky, i);
            if ((marks[i] & VIEW_BLOCK) == 0) any |= freeze(block, i);
        }
        return any;
    }

    private static boolean freeze(byte[][] layers, int section) {
        byte[] l = layers[section];
        if (l.length != LAYER_BYTES || isShared(l)) return false;
        byte[] p = uniform(l);
        if (p == null) p = ColdPack.pack(l);
        if (ColdPack.incompressible(p)) return false;
        layers[section] = p;
        return true;
    }

    /** 압축된 층 수(시험·측정용). */
    public int frozenLayers() {
        int n = 0;
        for (int i = 0; i < sections; i++) {
            if (skyFrozen(i)) n++;
            if (blockFrozen(i)) n++;
        }
        return n;
    }

    /**
     * 쓸 하늘빛 층. 공유 상수면 이 청크 몫으로 복사한다. 쓰기 사본(T-064)이면 아직 바꿔 가진 층이 아닐 때도 복사한다 — 원본 층은 보이는 쪽이
     * 읽고 있으므로 고치지 않는다.
     */
    public byte[] writableSky(int section) {
        byte[] l = sky(section);
        int m = marks[section];
        if (isShared(l) || base != null && (m & OWN_SKY) == 0 || (m & VIEW_SKY) != 0) {
            sky[section] = l = l.clone();
            marks[section] = (byte) (m & ~VIEW_SKY | OWN_SKY);
        }
        return l;
    }

    /** 쓸 블록빛 층({@link #writableSky} 와 같은 규칙). */
    public byte[] writableBlock(int section) {
        byte[] l = block(section);
        int m = marks[section];
        if (isShared(l) || base != null && (m & OWN_BLOCK) == 0 || (m & VIEW_BLOCK) != 0) {
            block[section] = l = l.clone();
            marks[section] = (byte) (m & ~VIEW_BLOCK | OWN_BLOCK);
        }
        return l;
    }

    /** 하늘빛 층 전체를 15 로(SkyLightEngine 의 Arrays.fill 0xFF) — 공유 FULL 로 바꿔 끼운다(쓰기 사본이면 게시 때 원본에도). */
    public void fillSkyFull(int section) {
        sky[section] = FULL;
        marks[section] = (byte) (marks[section] & ~VIEW_SKY | OWN_SKY);
    }

    /** 균일해진 층을 공유 상수로 되돌린다(내용은 그대로). 생성 풀의 미리 계산 끝에 부른다. */
    public void compact() {
        assert base == null : "쓰기 사본은 되돌리지 않는다(게시할 층 표시를 잃는다)";
        for (int i = 0; i < sections; i++) {
            byte[] s = uniform(sky[i]), b = uniform(block[i]);
            if (s != null) {
                sky[i] = s;
                marks[i] &= ~VIEW_SKY;
            }
            if (b != null) {
                block[i] = b;
                marks[i] &= ~VIEW_BLOCK;
            }
        }
        assert sharedIntact() : "공유 빛 층이 바뀌었다";
    }

    /** 공유 상수가 처음 내용 그대로인가(시험·-ea 점검용). */
    public static boolean sharedIntact() {
        for (int i = 0; i < LAYER_BYTES; i++) if (ZERO[i] != 0 || FULL[i] != (byte) 0xFF) return false;
        return true;
    }

    /** 공유가 아닌(이 청크만 가진) 층 수 — 메모리 측정용. */
    public int ownedLayers() {
        int n = 0;
        for (int i = 0; i < sections; i++) {
            if (!isShared(sky[i])) n++;
            if (!isShared(block[i])) n++;
        }
        return n;
    }

    /** 그 y 가 든 섹션의 층 배열 자리. */
    public int sectionIndex(int y) { return (y >> 4) - minSection; }

    private static int index(int x, int y, int z) { return (y & 15) << 8 | (z & 15) << 4 | (x & 15); }

    public static int get(byte[] layer, int x, int y, int z) {
        int i = index(x, y, z);
        int b = layer[i >> 1];
        return (i & 1) == 0 ? b & 15 : b >> 4 & 15;
    }

    /** 층 하나의 칸에 쓴다 — layer 는 writable* 로 얻은 것이어야 한다. */
    public static void set(byte[] layer, int x, int y, int z, int v) {
        assert !isShared(layer) : "공유 빛 층에 쓰기";
        int i = index(x, y, z);
        int b = layer[i >> 1];
        layer[i >> 1] = (byte) ((i & 1) == 0 ? b & 0xF0 | v & 15 : b & 15 | (v & 15) << 4);
    }

    public int skyAt(int x, int y, int z) { return get(sky(sectionIndex(y)), x, y, z); }

    public int blockAt(int x, int y, int z) { return get(block(sectionIndex(y)), x, y, z); }

    /** 하늘빛 한 칸 쓰기(층이 공유면 복사). */
    public void setSky(int x, int y, int z, int v) { set(writableSky(sectionIndex(y)), x, y, z, v); }

    /** 블록빛 한 칸 쓰기(층이 공유면 복사). */
    public void setBlock(int x, int y, int z, int v) { set(writableBlock(sectionIndex(y)), x, y, z, v); }
}

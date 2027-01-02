// 엑스레이 막기: 보내는 청크 사본에서 사방이 막힌 광석을 바꿔 넣는다. 진짜 월드·저장 파일은 건드리지 않는다.
package org.domi.furnace.server.world;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import org.domi.furnace.server.block.BlockInfo;
import org.domi.furnace.server.world.gen.NoiseWorldSource;

/**
 * 월드 하나의 설정을 상태별 표로 풀어 놓은 것(불변, 아무 스레드). 가리는 칸은 Paper 1.21.1 과 같다: 가릴 블록이고 여섯 이웃이 모두 막힌 블록인 칸.
 * 세계 바닥·천장 층과 공기뿐인 섹션은 그대로 둔다.
 *
 * <p>칸을 하나씩 보지 않고 섹션마다 "막힘"·"가릴 것" 비트 4096개를 만들어 long 64개로 한꺼번에 센다. 이웃 청크는 맞닿은 한 겹(면)의 막힘 비트만
 * 주인 region 스레드에서 떠서 넘기므로 직렬화 풀은 살아 있는 청크를 읽지 않는다.
 */
public final class AntiXray {

    /** 면 순서(이웃 청크 쪽). */
    static final int WEST = 0, EAST = 1, NORTH = 2, SOUTH = 3;
    static final int[] DX = {-1, 1, 0, 0}, DZ = {0, 0, -1, 1};

    /** 이웃 청크가 아직 없다: 막힌 것으로 본다(시야 끝 청크의 광석이 새지 않게). 올라오면 드러난 칸을 다시 보낸다. */
    static final long[] FACE_SOLID = new long[0];
    /** 이웃 청크를 이 스레드가 읽을 수 없다(region 이 합쳐지는 잠깐): 뚫린 것으로 보고 진짜 블록을 보낸다. */
    static final long[] FACE_OPEN = new long[0];

    private static final long ROW_X0 = 0x0001000100010001L, NOT_X0 = ~ROW_X0;
    /** 4비트를 16칸 줄 넷의 x=0 자리로 편다. */
    private static final long[] SPREAD = new long[16];
    static {
        for (int n = 0; n < 16; n++) for (int b = 0; b < 4; b++) if ((n >> b & 1) != 0) SPREAD[n] |= 1L << b * 16;
    }

    private final AntiXraySettings settings;
    private final boolean[] solid, hide;
    private final java.util.function.IntPredicate hidden;
    /** 모드 1 에서 넣을 상태(y 0 위·아래 섹션). */
    private final int fill, fillBelowZero;
    /** 모드 2·3 에서 섞어 넣을 상태들. */
    private final int[] fakes;
    private final int maxHeight, radius;
    /** 서버가 켜질 때마다 다른 값. 같은 칸은 늘 같은 가짜라 청크를 여러 번 받아 견줘도 진짜를 가려낼 수 없다. */
    private final long secret = ThreadLocalRandom.current().nextLong();

    private AntiXray(AntiXraySettings s, boolean[] solid, boolean[] hide, int fill, int fillBelowZero, int[] fakes) {
        this.settings = s;
        this.solid = solid;
        this.hide = hide;
        this.hidden = st -> hide[st];
        this.fill = fill;
        this.fillBelowZero = fillBelowZero;
        this.fakes = fakes;
        this.maxHeight = s.maxBlockHeight() >> 4 << 4;
        this.radius = Math.clamp(s.updateRadius(), 0, 2);
    }

    /** 꺼져 있으면 null. unknown 에는 모르는 블록 이름이 담긴다(그 이름은 건너뛴다). */
    static AntiXray create(AntiXraySettings s, BlockRegistry reg, DimensionType dim, Set<String> unknown) {
        if (s == null || !s.enabled()) return null;
        BlockInfo info = BlockInfo.get();
        int n = reg.totalStateCount();
        Set<String> names = reg.blockNames();
        boolean[] solid = new boolean[n], hide = new boolean[n];
        for (int st = 0; st < n; st++) solid[st] = info.redstoneConductor(st);
        for (String never : List.of("minecraft:spawner", "minecraft:barrier", "minecraft:shulker_box", "minecraft:slime_block", "minecraft:mangrove_roots")) {
            for (int st : reg.stateIdsForBlock(never)) solid[st] = false;
        }
        if (s.lavaObscures()) solid[reg.defaultStateId("minecraft:lava")] = true;

        boolean fake = s.engineMode() != AntiXraySettings.HIDE;
        List<Integer> fakes = new ArrayList<>();
        for (String raw : s.hiddenBlocks()) {
            String name = known(raw, names, unknown);
            if (name == null) continue;
            int def = reg.defaultStateId(name);
            if (fake) {
                if (info.hasBlockEntity(def)) continue;   // 가짜 상자는 만들 수 없다(Paper 와 같다)
                fakes.add(def);
            }
            hideAll(reg, info, name, def, hide);
        }
        if (fake) {
            for (String raw : s.replacementBlocks()) {
                String name = known(raw, names, unknown);
                if (name != null) hideAll(reg, info, name, reg.defaultStateId(name), hide);
            }
            if (fakes.isEmpty()) fakes.add(reg.defaultStateId("minecraft:diamond_ore"));
        }
        // Bukkit 환경 기준(데이터 팩이 더한 차원은 CUSTOM 이라 돌·심층암)
        String above = "minecraft:stone", below = "minecraft:deepslate";
        if (!dim.packLevel()) {
            if (dim.gen() == NoiseWorldSource.Dimension.NETHER) above = below = "minecraft:netherrack";
            else if (dim.gen() == NoiseWorldSource.Dimension.END) above = below = "minecraft:end_stone";
        }
        return new AntiXray(s, solid, hide, reg.defaultStateId(above), reg.defaultStateId(below),
                fakes.stream().mapToInt(Integer::intValue).toArray());
    }

    private static String known(String raw, Set<String> names, Set<String> unknown) {
        String name = raw.indexOf(':') < 0 ? "minecraft:" + raw : raw;
        if (names.contains(name)) return name;
        unknown.add(raw);
        return null;
    }

    private static void hideAll(BlockRegistry reg, BlockInfo info, String name, int def, boolean[] hide) {
        if (info.isAir(def)) return;
        for (int st : reg.stateIdsForBlock(name)) hide[st] = true;
    }

    public AntiXraySettings settings() { return settings; }

    /** 그 상태가 뒤를 가리는가. */
    public boolean solid(int state) { return solid[state]; }

    /** 그 상태가 가릴 대상인가(가려져 있을 수 있는가). */
    public boolean hides(int state) { return hide[state]; }

    /** 다시 보내는 둘레(0..2, 맨해튼 거리). */
    public int radius() { return radius; }

    /** 이 높이까지의 변경만 둘레를 다시 보낸다. */
    public int updateMaxY() { return maxHeight + settings.updateRadius() - 1; }

    /** 다루는 맨 위 섹션 번호(없으면 -1). */
    public int topSection(int minY, int sectionCount) { return Math.min((maxHeight >> 4) - (minY >> 4), sectionCount) - 1; }

    boolean mayHide(ChunkSection s) { return s.maybeHasBlock(hidden); }

    // ------------------------------------------------------------------ 이웃 면(주인 region 스레드)

    /**
     * col 의 한 면(side 쪽 맨 바깥 겹)의 막힘 비트: 섹션마다 long 4개, 칸 번호는 y*16 + (서·동 면은 z, 북·남 면은 x).
     * 클라이언트가 보는 상태로 잰다(사용자 블록의 모양).
     */
    long[] face(ChunkColumn col, int side) {
        int top = topSection(col.minY(), col.sectionCount());
        long[] out = new long[Math.max(0, top + 1) * 4];
        boolean looks = looksActive() && (org.domi.furnace.server.block.CustomBlockHooks.vanillaLooks() != null || col.hasCustomBlocks());
        for (int si = 0; si <= top; si++) {
            ChunkSection s = col.sectionForRead(si);
            if (!looks && s.face(solid, side, out, si * 4)) continue;
            for (int i = 0; i < 256; i++) {
                int y = i >> 4, k = i & 15;
                int x = side == WEST ? 0 : side == EAST ? 15 : k, z = side == NORTH ? 0 : side == SOUTH ? 15 : k;
                int st = s.blockAt(y << 8 | z << 4 | x);
                if (looks) st = org.domi.furnace.server.block.CustomBlockHooks.clientState(col, x, col.minY() + (si << 4) + y, z, st);
                if (solid[st]) out[si * 4 + (i >> 6)] |= 1L << (i & 63);
            }
        }
        return out;
    }

    /** 블록이 클라이언트에 다른 상태로 보일 수 있는가. */
    public static boolean looksActive() {
        var h = org.domi.furnace.server.block.CustomBlockHooks.get();
        return org.domi.furnace.server.block.CustomBlockHooks.vanillaLooks() != null || h != null && h.anyAppearance();
    }

    static boolean sameFace(long[] a, long[] b) {
        return a == b || a != FACE_SOLID && a != FACE_OPEN && b != FACE_SOLID && b != FACE_OPEN && Arrays.equals(a, b);
    }

    static boolean sameFaces(long[][] a, long[][] b) {
        for (int i = 0; i < 4; i++) if (!sameFace(a[i], b[i])) return false;
        return true;
    }

    // ------------------------------------------------------------------ 가리기(직렬화 풀)

    private static final class Scratch {
        long[] below = new long[64], here = new long[64], above = new long[64];
        long[] hide = new long[64], aboveHide = new long[64];
        /** hide·aboveHide 에 가릴 것이 있는가. */
        boolean any, aboveAny;
        final byte[] codes = new byte[256];
    }

    private static final ThreadLocal<Scratch> SCRATCH = ThreadLocal.withInitial(Scratch::new);

    /** 가릴 칸을 바꾼 사본. 바뀌는 칸이 없으면 snap 그대로. faces: 이웃 네 청크의 맞닿은 면. */
    ChunkSnapshot apply(ChunkSnapshot snap, int minY, long[][] faces) {
        ChunkSnapshot.Section[] secs = snap.sections();
        int top = topSection(minY, secs.length);
        Scratch t = SCRATCH.get();
        ChunkSnapshot.Section[] out = null;
        long[][] replaced = null;
        int ready = -2;   // t.here 에 비트가 들어 있는 섹션 번호(t.above 는 그 위 섹션)
        for (int si = 0; si <= top; si++) {
            ChunkSnapshot.Section s = secs[si];
            if (s.uniform(StateIds.AIR) || !s.mayHaveBlock(hidden)) continue;
            // 앞 섹션을 볼 때 센 것을 이어 쓴다(바로 이어지지 않으면 다시 센다)
            if (ready == si - 1) {
                long[] b = t.below, h = t.hide;
                t.below = t.here;
                t.here = t.above;
                t.above = b;
                t.hide = t.aboveHide;
                t.aboveHide = h;
                t.any = t.aboveAny;
            } else {
                if (si > 0) bits(secs[si - 1], t.below, t.hide, t.codes);
                t.any = bits(s, t.here, t.hide, t.codes);
            }
            if (si + 1 < secs.length) t.aboveAny = bits(secs[si + 1], t.above, t.aboveHide, t.codes);
            ready = si;
            if (!t.any) continue;
            // 맨 아래 섹션의 바닥 층·맨 위 섹션의 천장 층은 가리지 않는다
            if (si == 0) Arrays.fill(t.below, 0L);
            if (si == secs.length - 1) Arrays.fill(t.above, 0L);
            long[] mask = enclosed(t, faces, si);
            if (mask == null) continue;
            int[] blocks = s.packed() != null ? s.packed().unpack() : s.blocks().clone();
            fill(blocks, mask, snap.chunkX(), snap.chunkZ(), (minY >> 4) + si);
            if (out == null) {
                out = secs.clone();
                replaced = new long[secs.length][];
            }
            out[si] = s.withBlocks(blocks);
            replaced[si] = mask.clone();
        }
        if (out == null) return snap;
        // 가린 칸의 블록 엔티티(상자 자리 등)도 뺀다 — 남기면 그 목록만 읽어 자리를 알 수 있다
        List<ChunkSnapshot.BlockEntitySnapshot> bes = snap.blockEntities();
        List<ChunkSnapshot.BlockEntitySnapshot> kept = null;
        for (int i = 0; i < bes.size(); i++) {
            var be = bes.get(i);
            int ly = be.y() - minY;
            long[] m = ly < 0 || ly >> 4 >= replaced.length ? null : replaced[ly >> 4];
            int idx = (ly & 15) << 8 | be.localZ() << 4 | be.localX();
            if (m != null && (m[idx >> 6] >>> (idx & 63) & 1L) != 0) {
                if (kept == null) kept = new ArrayList<>(bes.subList(0, i));
            } else if (kept != null) {
                kept.add(be);
            }
        }
        return new ChunkSnapshot(snap.chunkX(), snap.chunkZ(), snap.heightmap(), snap.worldSurfaceHeightmap(), snap.noLeavesHeightmap(), out,
                kept == null ? bes : kept, snap.save(), snap.light());
    }

    /** 가릴 것(t.hide)이면서 여섯 이웃이 모두 막힌 칸만 남긴다. 없으면 null. */
    private static long[] enclosed(Scratch t, long[][] faces, int si) {
        long[] s = t.here, h = t.hide, below = t.below, above = t.above;
        long any = 0;
        for (int w = 0; w < 64; w++) {
            long m = h[w];
            if (m == 0) continue;
            int zq = w & 3;
            m &= w >= 4 ? s[w - 4] : below[w + 60];
            m &= w < 60 ? s[w + 4] : above[w - 60];
            if (m != 0) {
                m &= s[w] << 1 & NOT_X0 | SPREAD[(int) (faceWord(faces[WEST], si, w >> 4) >>> (w & 15) * 4) & 15];
                m &= s[w] >>> 1 & ~(ROW_X0 << 15) | SPREAD[(int) (faceWord(faces[EAST], si, w >> 4) >>> (w & 15) * 4) & 15] << 15;
                m &= s[w] << 16 | (zq > 0 ? s[w - 1] >>> 48 : row(faces[NORTH], si, w >> 2));
                m &= s[w] >>> 16 | (zq < 3 ? s[w + 1] << 48 : row(faces[SOUTH], si, w >> 2) << 48);
            }
            h[w] = m;
            any |= m;
        }
        return any == 0 ? null : h;
    }

    /** 면의 한 long(y 4줄). */
    private static long faceWord(long[] face, int si, int q) {
        if (face == FACE_SOLID) return -1L;
        return face == FACE_OPEN ? 0L : face[si * 4 + q];
    }

    /** 면의 y 한 줄(16칸). */
    private static long row(long[] face, int si, int y) { return faceWord(face, si, y >> 2) >>> (y & 3) * 16 & 0xFFFFL; }

    /** 섹션의 막힘 비트(solidOut)와 가릴 것 비트(hideOut). 가릴 것이 있으면 true. */
    private boolean bits(ChunkSnapshot.Section s, long[] solidOut, long[] hideOut, byte[] codes) {
        PaletteStorage src = s.packed();
        if (src != null) return src.classify(solid, hide, codes, solidOut, hideOut);
        int[] blocks = s.blocks();
        long any = 0;
        for (int w = 0; w < 64; w++) {
            long so = 0, hi = 0;
            for (int b = 0; b < 64; b++) {
                int st = blocks[w << 6 | b];
                if (solid[st]) so |= 1L << b;
                if (hide[st]) hi |= 1L << b;
            }
            solidOut[w] = so;
            hideOut[w] = hi;
            any |= hi;
        }
        return any != 0;
    }

    private void fill(int[] blocks, long[] mask, int cx, int cz, int sectionY) {
        int mode = settings.engineMode();
        int to = sectionY < 0 ? fillBelowZero : fill;
        long seed = mode == AntiXraySettings.HIDE ? 0L : mix(mix(secret ^ cx) ^ (long) cz << 32 ^ sectionY);
        for (int w = 0; w < 64; w++) {
            long m = mask[w];
            if (m == 0) continue;
            if (mode == AntiXraySettings.OBFUSCATE_LAYER) to = fakes[pick(mix(seed + (w >> 2)))];
            while (m != 0) {
                int idx = w << 6 | Long.numberOfTrailingZeros(m);
                m &= m - 1;
                blocks[idx] = mode == AntiXraySettings.OBFUSCATE ? fakes[pick(mix(seed + idx))] : to;
            }
        }
    }

    private int pick(long r) { return (int) ((r >>> 32) * fakes.length >>> 32); }

    /** splitmix64 마무리 섞기. */
    private static long mix(long z) {
        z += 0x9E3779B97F4A7C15L;
        z = (z ^ z >>> 30) * 0xBF58476D1CE4E5B9L;
        z = (z ^ z >>> 27) * 0x94D049BB133111EBL;
        return z ^ z >>> 31;
    }
}

// 레벨(region) 하나의 엔티티 저장소: 틱 목록(넣은 순서 — 바닐라 EntityTickList)과 구역(16³)별 목록(바닐라 EntitySectionStorage).
// 상자 조회는 바닐라처럼 구역 x 순으로, 같은 x 안에서는 SectionPos.asLong 의 아래 42비트(z 다음 y, 부호 없는) 순으로 돈다 —
// 줍기·합치기 순서가 바닐라와 같아진다.
package org.domi.furnace.server.entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;

public final class EntityStore {

    private final LinkedHashMap<Integer, Entity> byId = new LinkedHashMap<>();
    private final Map<UUID, Entity> byUuid = new HashMap<>();
    /** 구역 키 순서(inChunk 의 바닐라 순서용). 조회는 bySection(해시)으로 한다 — 같은 Section 을 가리킨다. */
    private final TreeMap<Long, Section> sections = new TreeMap<>();
    private final LongMap<Section> bySection = new LongMap<>();
    /** 몹만(바닐라 ServerLevel.navigatingMobs — 추적 시작한 Mob 전부). 블록 충돌 모양이 바뀔 때 길 다시 찾기 후보를 훑는다. */
    private final LinkedHashMap<Integer, Mob> mobs = new LinkedHashMap<>();
    /** 진행 중인 길찾기의 범위 기억({@link #mayRecomputePath}). */
    private final PathReach pathReach = new PathReach();
    /** 다음 순번(byId 의 넣은 순서와 같은 차례로 늘어난다 — orderAndDedupe 가 쓴다). */
    private long nextSeq;
    /** 넣기·빼기·구역 이동마다 는다(추적 후보 판정이 도중 변경을 알아챈다). */
    private int modCount;
    private long[] sortScratch = new long[0];
    private Entity[] orderScratch = new Entity[0];

    /**
     * 구역 하나(바닐라 EntitySection + ClassInstanceMultiMap): 넣은 순서 목록과, 한 번이라도 찾은 클래스별 목록.
     * 클래스별 목록은 전체 목록을 그 클래스로 거른 것과 순서까지 같다(넣기·빼기를 같이 한다).
     * 전체 목록은 자리 배열이다: 빼면 그 자리를 비워 두고(뒤를 당기지 않는다 — TNT 수천 개가 든 구역에서 하나씩 빠질 때 O(1)) 배열이 차면 순서대로 다시 채운다.
     * 자리마다 위치를 나란히 들고 있어({@link Entity#setPosRaw} 가 고친다) 폭발이 엔티티 객체를 만지지 않고 먼 것을 거른다.
     * 경계 상자도 나란히 들고 있어(엔티티가 상자를 바꿀 때마다 고친다) 상자 조회가 겹치는 엔티티의 객체만 만진다.
     * 붐비는 구역은 1칸 너비 기둥 16×16 으로 나눈 색인을 더 둔다({@link #near}) — 한 구역에 수천이 몰려 서로를 훑으면 전부 견주기가 n² 이 된다. 찾은 것은 자리 번호로 정렬해 순서를 지킨다.
     */
    public static final class Section {
        /** 이 구역의 청크 열. */
        final int cx, cz;
        /** 이 구역의 높이. */
        private final int sy;
        /** 이 구역이 든 열({@link #byColumn}). */
        private Column home;
        private final EntityStore store;
        /**
         * 플레이어별 보임 거울: 플레이어 칸({@link #trackSlot}) s 의 줄(words 낱말)에서 비트 i 는 "자리 i 엔티티의 추적기 seenBy 에 그 플레이어가 있다".
         * seenBy 가 바뀔 때마다({@link #viewChanged}) 같이 고쳐 늘 같다. stale 은 "그 뒤로 판정한 적이 없다"(보이기 규칙이 바뀌었거나 구역에 새로 듦) —
         * 거리는 그대로여도 다시 판정한다. tracked 는 추적기가 있는 자리, ranges 는 그 추적 거리다.
         */
        private long[] seen = NO_BITS, stale = NO_BITS, tracked = NO_BITS;
        private int[] ranges = new int[8];
        private int rows, words;
        /** 든 추적기 거리의 최솟값 이하·최댓값 이상(빼도 줄이지 않는다). */
        private int minRange = Integer.MAX_VALUE, maxRange;

        Section(EntityStore store, long key) {
            this.store = store;
            cx = (int) (key >> 42);
            cz = (int) (key << 22 >> 42);
            sy = (int) (key << 44 >> 44);
        }

        /** 넣은 순서. 빠진 자리는 null(위치는 NaN — 어떤 거리 비교에도 걸리지 않는다). [0, size) 만 본다. */
        Entity[] all = new Entity[8];
        private double[] xs = new double[8], ys = new double[8], zs = new double[8];
        private double[] x0 = new double[8], y0 = new double[8], z0 = new double[8], x1 = new double[8], y1 = new double[8], z1 = new double[8];
        int size;
        private int live;
        /** 든 엔더 드래곤 수(폭발은 부위 때문에 드래곤을 거리로 거를 수 없다). */
        private int dragons;
        private Class<?>[] classes = new Class<?>[0];
        private ArrayList<Entity>[] lists = newLists(0);

        @SuppressWarnings("unchecked")
        private static ArrayList<Entity>[] newLists(int n) { return (ArrayList<Entity>[]) new ArrayList[n]; }

        boolean isEmpty() { return live == 0; }

        void add(Entity e) {
            if (size == all.length) makeRoom();
            put(size++, e);
            live++;
            mirror(size - 1);
            if (e instanceof EnderDragon) dragons++;
            for (int i = 0; i < classes.length; i++) if (classes[i].isInstance(e)) lists[i].add(e);
        }

        private void put(int i, Entity e) {
            all[i] = e;
            xs[i] = e.x();
            ys[i] = e.y();
            zs[i] = e.z();
            box(i, e.boundingBox());
            e.section = this;
            e.sectionSlot = i;
        }

        /** 빈 자리를 당겨 채우고, 그래도 절반 넘게 차 있으면 두 배로. */
        private void makeRoom() {
            Entity[] old = all;
            int[] from = new int[live];
            int n = size, cap = live * 2 > old.length ? old.length * 2 : old.length;
            if (cap != old.length) {
                all = new Entity[cap];
                xs = java.util.Arrays.copyOf(xs, cap);
                ys = java.util.Arrays.copyOf(ys, cap);
                zs = java.util.Arrays.copyOf(zs, cap);
                x0 = java.util.Arrays.copyOf(x0, cap);
                y0 = java.util.Arrays.copyOf(y0, cap);
                z0 = java.util.Arrays.copyOf(z0, cap);
                x1 = java.util.Arrays.copyOf(x1, cap);
                y1 = java.util.Arrays.copyOf(y1, cap);
                z1 = java.util.Arrays.copyOf(z1, cap);
            }
            int m = 0;
            for (int i = 0; i < n; i++) {
                Entity e = old[i];
                if (e == null) continue;
                all[m] = e;
                xs[m] = xs[i];
                ys[m] = ys[i];
                zs[m] = zs[i];
                x0[m] = x0[i];
                y0[m] = y0[i];
                z0[m] = z0[i];
                x1[m] = x1[i];
                y1[m] = y1[i];
                z1[m] = z1[i];
                from[m] = i;
                e.sectionSlot = m++;
            }
            if (rows > 0) moveMirror(from, m);
            if (all == old) java.util.Arrays.fill(all, m, n, null);
            size = m;
            indexed = false;   // 자리 번호가 바뀌었다
        }

        void remove(Entity e) {
            int i = e.sectionSlot;
            if (e.section == this) {
                e.section = null;
            } else {   // 다른 저장소에 먼저 들어갔다 — 자리는 그쪽 것이므로 찾아서 뺀다
                for (i = 0; i < size && all[i] != e; i++) { }
                if (i == size) return;
            }
            all[i] = null;
            xs[i] = Double.NaN;
            x0[i] = Double.NaN;
            live--;
            unmirror(i);
            if (indexed) unlink(i);
            if (live == 0) {
                size = 0;
                minRange = Integer.MAX_VALUE;
                maxRange = 0;
                indexed = false;
            }
            if (e instanceof EnderDragon) dragons--;
            for (int k = 0; k < classes.length; k++) if (classes[k].isInstance(e)) removeFrom(lists[k], e, i);
        }

        /** 클래스별 목록에서 뺀다. 목록도 넣은 순서라 자리 번호가 오름차순이다 — 이진 탐색으로 찾고, 자리가 남의 것이 된 드문 때만 처음부터 찾는다. */
        private static void removeFrom(ArrayList<Entity> list, Entity e, int slot) {
            int lo = 0, hi = list.size() - 1;
            while (lo <= hi) {
                int mid = lo + hi >>> 1, at = list.get(mid).sectionSlot;
                if (list.get(mid) == e) {
                    list.remove(mid);
                    return;
                }
                if (at < slot) lo = mid + 1;
                else hi = mid - 1;
            }
            list.remove(e);
        }

        // ---- 플레이어별 보임 기억(ChunkLevel.playerMovedCandidates)

        /** 줄 수와 줄 너비를 지금 플레이어 칸 수와 배열 크기에 맞춘다. */
        private void fitMirror() {
            int r = store.slotRows, w = all.length + 63 >>> 6;
            if (r == rows && w == words) return;
            long[] s2 = new long[r * w], d2 = new long[r * w];
            int copy = Math.min(w, words);
            for (int k = 0; k < Math.min(r, rows); k++) {
                System.arraycopy(seen, k * words, s2, k * w, copy);
                System.arraycopy(stale, k * words, d2, k * w, copy);
            }
            seen = s2;
            stale = d2;
            tracked = java.util.Arrays.copyOf(tracked, w);
            rows = r;
            words = w;
        }

        /** 자리 i 의 거울 줄을 추적기에서 다시 읽는다(넣기, 추적 시작, 추적 거리 바뀜, 보는 사람 여럿이 바뀜). */
        private void mirror(int i) {
            if (store.slotRows == 0) return;
            fitMirror();
            int w = i >>> 6;
            long bit = 1L << i;
            EntityTracker t = all[i].tracker;
            for (int k = w, end = rows * words; k < end; k += words) {
                seen[k] &= ~bit;
                stale[k] |= bit;
            }
            if (t == null) {
                tracked[w] &= ~bit;
                return;
            }
            tracked[w] |= bit;
            if (ranges.length < all.length) ranges = java.util.Arrays.copyOf(ranges, all.length);
            ranges[i] = t.range();
            minRange = Math.min(minRange, t.range());
            maxRange = Math.max(maxRange, t.range());
            t.markViewers(store, seen, w, words, bit);
        }

        private void unmirror(int i) {
            if (rows == 0) return;
            int w = i >>> 6;
            long keep = ~(1L << i);
            for (int k = w, end = rows * words; k < end; k += words) seen[k] &= keep;
            tracked[w] &= keep;
        }

        /** 자리 from[m] 이 m 으로 당겨졌다(모두 앞으로만 간다). */
        private void moveMirror(int[] from, int n) {
            int oldWords = words;
            long[] s = seen, d = stale, t = tracked;
            words = all.length + 63 >>> 6;
            seen = new long[rows * words];
            stale = new long[rows * words];
            tracked = new long[words];
            if (ranges.length < all.length) ranges = java.util.Arrays.copyOf(ranges, all.length);
            for (int m = 0; m < n; m++) {
                int o = from[m];
                ranges[m] = ranges[o];
                tracked[m >>> 6] |= (t[o >>> 6] >>> o & 1L) << m;
            }
            for (int r = 0; r < rows; r++) {
                int a = r * oldWords, b = r * words;
                for (int m = 0; m < n; m++) {
                    int o = from[m];
                    seen[b + (m >>> 6)] |= (s[a + (o >>> 6)] >>> o & 1L) << m;
                    stale[b + (m >>> 6)] |= (d[a + (o >>> 6)] >>> o & 1L) << m;
                }
            }
        }

        /** 플레이어 칸 하나를 처음 채운다. */
        private void mirrorRow(int slot, Player p) {
            fitMirror();
            java.util.Arrays.fill(tracked, 0L);
            java.util.Arrays.fill(seen, slot * words, (slot + 1) * words, 0L);
            java.util.Arrays.fill(stale, slot * words, (slot + 1) * words, -1L);
            if (ranges.length < all.length) ranges = java.util.Arrays.copyOf(ranges, all.length);
            for (int i = 0; i < size; i++) {
                EntityTracker t = all[i] == null ? null : all[i].tracker;
                if (t == null) continue;
                tracked[i >>> 6] |= 1L << i;
                ranges[i] = t.range();
                minRange = Math.min(minRange, t.range());
                maxRange = Math.max(maxRange, t.range());
                if (t.isSeenBy(p)) seen[slot * words + (i >>> 6)] |= 1L << i;
            }
        }

        private void sees(int slot, int i, boolean sees) {
            int k = slot * words + (i >>> 6);
            if (sees) seen[k] |= 1L << i;
            else seen[k] &= ~(1L << i);
        }

        /**
         * 이 플레이어에 대해 {@link EntityTracker#updatePlayer} 가 무엇이든 바꿀 수 있는 엔티티만 out 에 낸다(순서 없음). 추적 거리 안(updatePlayer 와 같은 식)인데
         * 안 보고 있거나, 밖인데 보고 있거나, 보고 있지만 판정한 적이 없는 것이다. 나머지는 updatePlayer 를 불러도 그대로다.
         * 구역 상자가 통째로 거리 안이거나 밖이면 자리마다 재지 않는다. blind 는 "아무것도 볼 수 없는 플레이어"(추적에서 빠짐).
         * 이 구역의 청크를 아직 안 받은 플레이어({@link ChunkTracked})에게는 거리 안의 것도 밖과 같다 — 거리 안에 든 것이 있을 때만 묻는다.
         */
        public void changesFor(int slot, double px, double pz, int viewBlocks, boolean blind, ChunkTracked chunk, Consumer<Entity> out) {
            double x0 = cx << 4, z0 = cz << 4;
            double farX = Math.max(Math.abs(px - x0), Math.abs(px - (x0 + 16))), farZ = Math.max(Math.abs(pz - z0), Math.abs(pz - (z0 + 16)));
            double nearX = Math.max(0.0, Math.max(x0 - px, px - (x0 + 16))), nearZ = Math.max(0.0, Math.max(z0 - pz, pz - (z0 + 16)));
            double rMin = Math.min(minRange, viewBlocks), rMax = Math.min(maxRange, viewBlocks);
            boolean none = blind || nearX * nearX + nearZ * nearZ > rMax * rMax;
            boolean every = !none && farX * farX + farZ * farZ <= rMin * rMin;
            boolean asked = false;
            int base = slot * words;
            for (int w = 0, n = size + 63 >>> 6; w < n; w++) {
                long in = none ? 0L : every ? tracked[w] : within(w, px, pz, viewBlocks);
                if (in != 0L && !asked) {
                    asked = true;
                    if (!chunk.test(cx, cz)) {
                        none = true;
                        in = 0L;
                    }
                }
                long s = seen[base + w];
                for (long d = (s ^ in) | s & stale[base + w]; d != 0; d &= d - 1) out.accept(all[(w << 6) + Long.numberOfTrailingZeros(d)]);
            }
        }

        /** 판정하는 플레이어가 그 청크를 받았는가({@link EntityTracker.Viewers#chunkTracked}). */
        public interface ChunkTracked { boolean test(int cx, int cz); }

        private long within(int w, double px, double pz, int viewBlocks) {
            long in = 0L;
            for (long t = tracked[w]; t != 0; t &= t - 1) {
                int i = (w << 6) + Long.numberOfTrailingZeros(t);
                double dx = px - xs[i], dz = pz - zs[i], r = Math.min(ranges[i], viewBlocks);
                if (dx * dx + dz * dz <= r * r) in |= t & -t;
            }
            return in;
        }

        public int cx() { return cx; }

        public int cz() { return cz; }

        // ---- 기둥 색인(붐비는 구역만, 처음 조회할 때 만든다)

        /** 이만큼은 살아 있어야 색인을 쓴다. */
        private static final int CROWD = 48;
        private boolean indexed;
        /** 색인의 (0, 0) 기둥 좌표. 상자가 구역 밖으로 나가면 가장자리 기둥으로 친다(넣기와 찾기가 같은 규칙이라 빠뜨리지 않는다). */
        private int baseX, baseZ;
        /** 색인에 든 상자의 가장 큰 너비(x·z). */
        private double widest;
        /** 기둥마다 첫 자리와 수, 자리마다 앞·뒤 자리와 기둥(-1 없음). */
        private int[] head, count, prev, next, column;
        /** 찾은 자리를 담는 버퍼: [0] 이 개수. 쓰는 동안은 null(조회 안의 조회는 새 것을 받는다). */
        private int[] spare;

        private static int clamp(int c) { return c < 0 ? 0 : Math.min(c, 15); }

        private void index() {
            if (head == null) {
                head = new int[256];
                count = new int[256];
            }
            if (column == null || column.length != all.length) {
                prev = new int[all.length];
                next = new int[all.length];
                column = new int[all.length];
            }
            java.util.Arrays.fill(head, -1);
            java.util.Arrays.fill(count, 0);
            java.util.Arrays.fill(column, -1);
            widest = 0.0;
            for (int i = 0; i < size; i++) {
                if (all[i] == null) continue;
                baseX = Entity.floor(xs[i]) & ~15;
                baseZ = Entity.floor(zs[i]) & ~15;
                break;
            }
            indexed = true;
            for (int i = 0; i < size; i++) if (all[i] != null) link(i);
        }

        /** 자리 i 를 상자의 작은 쪽 모서리가 있는 기둥에 둔다. */
        private void link(int i) {
            double w = Math.max(x1[i] - x0[i], z1[i] - z0[i]);
            if (w > widest) widest = w;
            int c = clamp(Entity.floor(z0[i]) - baseZ) << 4 | clamp(Entity.floor(x0[i]) - baseX);
            if (column[i] == c) return;
            unlink(i);
            int h = head[c];
            column[i] = c;
            prev[i] = -1;
            next[i] = h;
            if (h >= 0) prev[h] = i;
            head[c] = i;
            count[c]++;
        }

        private void unlink(int i) {
            int c = column[i];
            if (c < 0) return;
            column[i] = -1;
            count[c]--;
            if (prev[i] >= 0) next[prev[i]] = next[i];
            else head[c] = next[i];
            if (next[i] >= 0) prev[next[i]] = prev[i];
        }

        /**
         * 상자와 겹치는(nextHit 과 같은 비교) 자리들을 오름차순으로 [1..] 에, 개수를 [0] 에. 다 쓰면 {@link #release} 로 돌려준다.
         * 한산하거나 둘레 기둥에 든 것이 많아 전부 훑는 편이 나으면 null.
         */
        int[] near(AABB box) {
            if (live < CROWD) return null;
            if (!indexed) index();
            // 겹치면 x0 < 상자 끝 이고 x0 > 상자 처음 - 너비 다. 뺄셈 반올림을 덮게 조금 넓힌다
            int ax = clamp(Entity.floor(box.minX() - widest - 1.0E-3) - baseX), bx = clamp(Entity.floor(box.maxX()) - baseX);
            int az = clamp(Entity.floor(box.minZ() - widest - 1.0E-3) - baseZ), bz = clamp(Entity.floor(box.maxZ()) - baseZ);
            if ((bx - ax + 1) * (bz - az + 1) > 128) return null;
            int n = 0;
            for (int cz = az; cz <= bz; cz++) for (int cx = ax; cx <= bx; cx++) n += count[cz << 4 | cx];
            if (n * 3 > size) return null;
            int[] out = spare;
            spare = null;
            if (out == null || out.length <= n) out = new int[Math.max(16, n * 2)];
            double qx0 = box.minX(), qy0 = box.minY(), qz0 = box.minZ(), qx1 = box.maxX(), qy1 = box.maxY(), qz1 = box.maxZ();
            int k = 0;
            for (int cz = az; cz <= bz; cz++) {
                for (int cx = ax; cx <= bx; cx++) {
                    for (int i = head[cz << 4 | cx]; i >= 0; i = next[i]) {
                        if (x0[i] < qx1 && x1[i] > qx0 && z0[i] < qz1 && z1[i] > qz0 && y0[i] < qy1 && y1[i] > qy0) out[++k] = i;
                    }
                }
            }
            out[0] = k;
            if (k > 1) java.util.Arrays.sort(out, 1, k + 1);
            return out;
        }

        void release(int[] near) { spare = near; }

        /** 자리 i 의 엔티티가 움직였다. */
        void position(int i, double x, double y, double z) {
            xs[i] = x;
            ys[i] = y;
            zs[i] = z;
        }

        /** 자리 i 의 엔티티의 경계 상자가 바뀌었다. */
        void box(int i, AABB b) {
            x0[i] = b.minX();
            y0[i] = b.minY();
            z0[i] = b.minZ();
            x1[i] = b.maxX();
            y1[i] = b.maxY();
            z1[i] = b.maxZ();
            if (indexed) link(i);
        }

        /** 자리 i 부터 상자와 겹치는(AABB.intersects 와 같은 비교) 첫 자리. 없으면 -1. 빈 자리는 x0 이 NaN 이라 걸리지 않는다. */
        int nextHit(int i, AABB box) {
            double qx0 = box.minX(), qy0 = box.minY(), qz0 = box.minZ(), qx1 = box.maxX(), qy1 = box.maxY(), qz1 = box.maxZ();
            double[] x0 = this.x0, x1 = this.x1;
            for (int n = size; i < n; i++) {
                if (x0[i] < qx1 && x1[i] > qx0 && z0[i] < qz1 && z1[i] > qz0 && y0[i] < qy1 && y1[i] > qy0) return i;
            }
            return -1;
        }

        /** 아직 안 끝난 자리({@link EntityStore#forEachPending}). pendingPass 가 지금 훑기가 아니면 낡은 것이다. */
        private long[] pending = NO_BITS;
        private int pendingPass;

        private void visitPending(int pass, AABB box, Predicate<Entity> out) {
            int words = size + 63 >>> 6;
            if (pendingPass != pass) {
                pendingPass = pass;
                if (pending.length < words) pending = new long[all.length + 63 >>> 6];
                java.util.Arrays.fill(pending, 0L);
                for (int i = 0; i < size; i++) if (all[i] != null) pending[i >>> 6] |= 1L << i;
            }
            double qx0 = box.minX(), qy0 = box.minY(), qz0 = box.minZ(), qx1 = box.maxX(), qy1 = box.maxY(), qz1 = box.maxZ();
            for (int w = 0; w < words; w++) {
                for (long left = pending[w]; left != 0; left &= left - 1) {
                    int i = (w << 6) + Long.numberOfTrailingZeros(left);
                    if (x0[i] < qx1 && x1[i] > qx0 && z0[i] < qz1 && z1[i] > qz0 && y0[i] < qy1 && y1[i] > qy0 && out.test(all[i])) pending[w] &= ~(1L << i);
                }
            }
        }

        /** 상자와 겹치는 그 클래스(null 이면 모두)의 엔티티를 넣은 순서로 out 에 더한다(null 이면 만든다). */
        ArrayList<Entity> hits(AABB box, Class<?> cls, ArrayList<Entity> out) {
            boolean any = cls == null || cls.isAssignableFrom(Entity.class);
            ArrayList<Entity> list = any ? null : find(cls);
            // 그 클래스가 드물면 그 목록만, 아니면 색인이나 상자 배열로(객체를 하나씩 만지는 것보다 싸다). 순서는 어느 쪽이든 넣은 순서다
            if (any || list.size() * 4 > size) {
                int[] near = near(box);
                if (near != null) {
                    for (int k = 1; k <= near[0]; k++) {
                        Entity e = all[near[k]];
                        if (any || cls.isInstance(e)) (out == null ? out = new ArrayList<>(4) : out).add(e);
                    }
                    release(near);
                    return out;
                }
                for (int i = nextHit(0, box); i >= 0; i = nextHit(i + 1, box)) {
                    Entity e = all[i];
                    if (any || cls.isInstance(e)) (out == null ? out = new ArrayList<>(4) : out).add(e);
                }
                return out;
            }
            for (int i = 0, n = list.size(); i < n; i++) {
                Entity e = list.get(i);
                if (e.boundingBox().intersects(box)) (out == null ? out = new ArrayList<>(4) : out).add(e);
            }
            return out;
        }

        public void forEach(Consumer<Entity> out) {
            for (int i = 0; i < size; i++) {
                Entity e = all[i];
                if (e != null) out.accept(e);
            }
        }

        /** 그 클래스의 엔티티(넣은 순서). */
        private ArrayList<Entity> find(Class<?> cls) {
            for (int i = 0; i < classes.length; i++) if (classes[i] == cls) return lists[i];
            ArrayList<Entity> l = new ArrayList<>();
            for (int i = 0; i < size; i++) if (cls.isInstance(all[i])) l.add(all[i]);
            int n = classes.length;
            classes = java.util.Arrays.copyOf(classes, n + 1);
            lists = java.util.Arrays.copyOf(lists, n + 1);
            classes[n] = cls;
            lists[n] = l;
            return l;
        }
    }

    private Section section(long key) { return bySection.get(key); }

    /** 비지 않은 구역이 있는 청크 열 하나와 그 구역들(순서 없음). */
    private static final class Column {
        final int cx, cz;
        Section[] sections = new Section[2];
        int count;
        /** {@link #columns} 에서의 자리. */
        int slot;

        Column(int cx, int cz) {
            this.cx = cx;
            this.cz = cz;
        }
    }

    /**
     * 비지 않은 구역이 있는 청크 열들: 열 좌표로 찾는 표와 전부 늘어놓은 배열(순서 없음). 높이가 큰 상자(활성 범위)와 넓은 열 훑기(추적 후보)가
     * 빈 구역 자리를 하나하나 묻거나 TreeMap 을 타지 않고 있는 구역만 본다. {@link #sections}·{@link #bySection} 과 늘 같은 구역을 담는다.
     */
    private final LongMap<Column> byColumn = new LongMap<>();
    private Column[] columns = new Column[16];
    private int columnCount;

    private static long columnKey(int cx, int cz) { return (long) cx << 32 | cz & 0xFFFFFFFFL; }

    private void addToColumn(Section s) {
        long k = columnKey(s.cx, s.cz);
        Column c = byColumn.get(k);
        if (c == null) {
            c = new Column(s.cx, s.cz);
            byColumn.put(k, c);
            if (columnCount == columns.length) columns = java.util.Arrays.copyOf(columns, columnCount * 2);
            c.slot = columnCount;
            columns[columnCount++] = c;
        }
        if (c.count == c.sections.length) c.sections = java.util.Arrays.copyOf(c.sections, c.count * 2);
        c.sections[c.count++] = s;
        s.home = c;
    }

    private void removeFromColumn(Section s) {
        Column c = s.home;
        s.home = null;
        int i = 0;
        while (c.sections[i] != s) i++;
        c.sections[i] = c.sections[--c.count];
        c.sections[c.count] = null;
        if (c.count > 0) return;
        byColumn.remove(columnKey(c.cx, c.cz));
        Column last = columns[--columnCount];
        columns[c.slot] = last;
        last.slot = c.slot;
        columns[columnCount] = null;
    }

    /** 열 cx0..cx1 × cz0..cz1 가운데 비지 않은 구역이 있는 열을 훑는다(순서 없음). 있는 열이 상자의 열보다 적으면 있는 열을, 아니면 상자를 돈다. */
    private void forEachColumn(int cx0, int cx1, int cz0, int cz1, Consumer<Column> out) {
        if (columnCount <= ((long) cx1 - cx0 + 1) * ((long) cz1 - cz0 + 1)) {
            for (int i = 0; i < columnCount; i++) {
                Column c = columns[i];
                if (c.cx >= cx0 && c.cx <= cx1 && c.cz >= cz0 && c.cz <= cz1) out.accept(c);
            }
            return;
        }
        for (int cx = cx0; cx <= cx1; cx++) {
            for (int cz = cz0; cz <= cz1; cz++) {
                Column c = byColumn.get(columnKey(cx, cz));
                if (c != null) out.accept(c);
            }
        }
    }

    private Section sectionOrNew(long key) {
        Section s = bySection.get(key);
        if (s == null) {
            s = new Section(this, key);
            bySection.put(key, s);
            sections.put(key, s);
            addToColumn(s);
        }
        return s;
    }

    public boolean isEmpty() { return byId.isEmpty(); }

    public int size() { return byId.size(); }

    public Entity get(int id) { return byId.get(id); }

    public Entity get(UUID uuid) { return byUuid.get(uuid); }

    public boolean containsUuid(UUID uuid) { return byUuid.containsKey(uuid); }

    /** 넣기·빼기·구역 이동 횟수(바뀌었는지만 본다). */
    public int modCount() { return modCount; }

    // ------------------------------------------------------------------ 플레이어별 보임 기억

    private static final long[] NO_BITS = new long[0];
    /** 이 저장소에서 움직임을 판정한 플레이어 → 구역 거울의 줄. 떠난 플레이어의 줄은 {@link #pruneTrackSlots} 가 놓아 다시 쓴다. */
    private final java.util.IdentityHashMap<Player, Integer> trackSlots = new java.util.IdentityHashMap<>();
    private final java.util.BitSet usedSlots = new java.util.BitSet();
    /** 구역 거울이 갖출 줄 수. 0 이면 거울을 두지 않는다(판정한 플레이어가 없는 저장소). */
    private int slotRows;

    /** p 의 줄. 처음이면 모든 구역에 만든다. */
    public int trackSlot(Player p) {
        Integer s = trackSlots.get(p);
        if (s == null) {
            s = usedSlots.nextClearBit(0);
            usedSlots.set(s);
            trackSlots.put(p, s);
            if (s >= slotRows) slotRows = Math.max(4, s * 2);
            for (int i = 0; i < columnCount; i++) for (int k = 0; k < columns[i].count; k++) columns[i].sections[k].mirrorRow(s, p);
        }
        return s;
    }

    /** present 가 아닌 플레이어의 줄을 놓는다(돌아오면 처음부터 다시 본다). */
    public void pruneTrackSlots(Predicate<Player> present) {
        for (var it = trackSlots.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            if (present.test(en.getKey())) continue;
            usedSlots.clear(en.getValue());
            it.remove();
        }
    }

    /** 보이기 규칙이 바뀌었다 — 모든 쌍을 한 번씩 다시 판정하게 한다. */
    public void forgetAllSeen() {
        for (Section s : sections.values()) java.util.Arrays.fill(s.stale, -1L);
    }

    /** p 가 e 를 보기 시작했거나 그만 본다(p 가 null 이면 여럿 또는 추적 거리가 바뀜). */
    static void viewChanged(Entity e, Player p) {
        EntityStore st = e.store;
        Section s = e.section;
        if (st == null || s == null || s.store != st) return;   // 저장소 밖 — 넣을 때 구역이 다시 읽는다
        if (p == null) {
            s.mirror(e.sectionSlot);
        } else {
            Integer slot = st.trackSlots.get(p);
            if (slot != null) s.sees(slot, e.sectionSlot, e.tracker != null && e.tracker.isSeenBy(p));
        }
    }

    /** 플레이어 줄 slot 에 대해 e 를 판정했다. */
    public void judged(Entity e, int slot) {
        Section s = e.section;
        if (e.store == this && s != null && s.store == this) s.stale[slot * s.words + (e.sectionSlot >>> 6)] &= ~(1L << e.sectionSlot);
    }

    /** 플레이어 p 의 줄(없으면 -1). */
    int slotOf(Player p) {
        Integer s = trackSlots.get(p);
        return s == null ? -1 : s;
    }

    /** 비지 않은 구역이 있는 청크 열 수. */
    public int columnCount() { return columnCount; }

    /** 비지 않은 구역 모두(순서 없음). 콜백이 저장소를 바꾸면 안 된다. */
    public void forEachSection(Consumer<Section> out) {
        for (int i = 0; i < columnCount; i++) for (int k = 0; k < columns[i].count; k++) out.accept(columns[i].sections[k]);
    }

    /** 추적기를 새로 달았거나 거리를 바꿨다. */
    public void trackingChanged(Entity e) { viewChanged(e, null); }

    /** contains 와 같은 답을 필드 하나로(추적 후보 거르기용). */
    public boolean holds(Entity e) { return e.store == this; }

    /** entityTickList.contains. */
    public boolean contains(Entity e) { return byId.get(e.id()) == e; }

    /** 이 저장소의 드래곤(파트를 찾을 때 구역을 훑지 않게). */
    private final List<EnderDragon> dragons = new ArrayList<>(0);

    /** 넣는다. 같은 UUID 가 이미 있으면 넣지 않는다(바닐라 addEntityUuid). */
    public boolean add(Entity e) {
        if (byUuid.containsKey(e.uuid())) return false;
        Entity prev = byId.put(e.id(), e);
        e.storeSeq = prev != null ? prev.storeSeq : nextSeq++;   // 같은 id 키를 덮으면 LinkedHashMap 은 옛 자리를 지킨다
        if (prev != null && prev != e && prev.store == this) prev.store = null;
        e.store = this;
        modCount++;
        byUuid.put(e.uuid(), e);
        if (prev instanceof EnderDragon) dragons.remove(prev);
        if (e instanceof EnderDragon d) dragons.add(d);
        if (e instanceof Mob m) {
            mobs.put(e.id(), m);
            pathReach.changed();
        }
        e.storedSection = e.sectionKey();
        sectionOrNew(e.storedSection).add(e);
        return true;
    }

    public boolean remove(Entity e) {
        Entity had = byId.remove(e.id());
        if (had == null) return false;
        if (had.store == this) had.store = null;
        modCount++;
        byUuid.remove(e.uuid());
        if (had instanceof EnderDragon) dragons.remove(had);
        if (e instanceof Mob) {
            mobs.remove(e.id());
            pathReach.changed();
        }
        // 목록에 넣을 때의 구역 키로 뺀다 — 추적기가 없는 동안(스폰 이벤트 처리기 안 등)에는 setPosRaw 가 구역 이동을 알리지 않아
        // e.sectionKey() 가 이미 새 구역이면 옛 구역 목록에 지운 엔티티가 남는다
        removeFromSection(e, e.storedSection);
        return true;
    }

    /** 구역이 바뀌었다 — 옛 구역에서 빼 새 구역 끝에 단다. 옛 구역은 저장소가 기억한 키({@code storedSection})가 기준이다(알림을 놓쳤어도 맞는다). */
    public void moved(Entity e) {
        if (!byId.containsKey(e.id())) return;
        if (e.storedSection == e.sectionKey()) return;   // 이미 그 구역 목록에 있다
        modCount++;
        removeFromSection(e, e.storedSection);
        e.storedSection = e.sectionKey();
        sectionOrNew(e.storedSection).add(e);
    }

    private void removeFromSection(Entity e, long key) {
        Section s = bySection.get(key);
        if (s == null) return;
        s.remove(e);
        if (s.isEmpty()) {
            bySection.remove(key);
            sections.remove(key);
            removeFromColumn(s);
        }
    }

    /** 틱 목록 사본(넣은 순서) — 틱 중에 넣은 엔티티는 다음 틱부터 돈다. */
    public List<Entity> tickSnapshot() { return new ArrayList<>(byId.values()); }

    public Iterable<Entity> all() { return byId.values(); }

    /** 이 레벨의 몹(넣은 순서, 바닐라 navigatingMobs). 훑는 동안 넣거나 빼면 안 된다. */
    public java.util.Collection<Mob> mobs() { return mobs.values(); }

    /** 몹이 움직였거나 길찾기의 길·미룬 표시가 바뀌었다({@link #mayRecomputePath} 의 기억을 버린다). */
    public void pathsChanged() { pathReach.changed(); }

    /**
     * pos 의 충돌 모양이 바뀌면 길을 다시 찾을 몹이 있을 수 있는가. 거짓이면 {@link #mobs} 를 훑어도 shouldRecomputePath 가 모두 거짓이다.
     * 한꺼번에 많은 칸을 바꾸는 동안(몹은 가만히 있다)에는 칸마다 모든 몹을 훑지 않고 진행 중인 길의 범위만 본다.
     */
    public boolean mayRecomputePath(org.domi.furnace.server.block.Pos pos) { return pathReach.mayReach(mobs.values(), pos); }

    /** 청크 열(cx, cz)의 구역 minSy..maxSy 에 든 엔티티를 훑는다(지워진 것 포함 — 부른 쪽이 거른다). 목록을 복사하지 않는다. */
    public void forEachInColumn(int cx, int cz, int minSy, int maxSy, Consumer<Entity> out) {
        for (int sy = minSy; sy <= maxSy; sy++) {
            Section sec = section(Entity.sectionKey(cx, sy, cz));
            if (sec == null) continue;
            sec.forEach(out);
        }
    }

    /** 청크 열 cx0..cx1 × cz0..cz1 의 모든 높이 구역에 든 엔티티를 훑는다(지워진 것 포함, 순서 없음 — 부른 쪽이 orderAndDedupe 로 맞춘다). */
    public void forEachInColumns(int cx0, int cx1, int cz0, int cz1, Consumer<Entity> out) {
        forEachSectionInColumns(cx0, cx1, cz0, cz1, sec -> sec.forEach(out));
    }

    /** 청크 열 cx0..cx1 × cz0..cz1 의 비지 않은 구역(같은 열끼리 잇달아 나온다, 그 밖의 순서는 없다). 콜백이 저장소를 바꾸면 안 된다. */
    public void forEachSectionInColumns(int cx0, int cx1, int cz0, int cz1, Consumer<Section> out) {
        forEachColumn(cx0, cx1, cz0, cz1, c -> {
            for (int i = 0; i < c.count; i++) out.accept(c.sections[i]);
        });
    }

    /**
     * buf[0..n) 을 이 저장소의 틱 목록 순서(all() 순서)로 늘어놓고 겹친 것을 지운다. 모두 이 저장소에 든 엔티티여야 한다. 남은 개수를 돌려준다.
     */
    public int orderAndDedupe(Entity[] buf, int n) {
        if (n <= 1) return n;
        if (n < (1 << 21) && nextSeq < (1L << 42)) {
            long[] k = sortScratch.length >= n ? sortScratch : (sortScratch = new long[Math.max(n, sortScratch.length * 2)]);
            for (int i = 0; i < n; i++) k[i] = buf[i].storeSeq << 21 | i;   // 순번이 같으면(같은 엔티티) 첨자로 — 아무거나 하나 남긴다
            java.util.Arrays.sort(k, 0, n);
            Entity[] tmp = orderScratch.length >= n ? orderScratch : (orderScratch = new Entity[Math.max(n, orderScratch.length * 2)]);
            int m = 0;
            long last = -1;
            for (int i = 0; i < n; i++) {
                long seq = k[i] >>> 21;
                if (seq == last) continue;
                last = seq;
                tmp[m++] = buf[(int) (k[i] & ((1 << 21) - 1))];
            }
            System.arraycopy(tmp, 0, buf, 0, m);
            java.util.Arrays.fill(tmp, 0, m, null);   // 지운 엔티티를 붙잡아 두지 않게
            return m;
        }
        java.util.Arrays.sort(buf, 0, n, java.util.Comparator.comparingLong((Entity e) -> e.storeSeq));
        int m = 0;
        for (int i = 0; i < n; i++) if (m == 0 || buf[m - 1].storeSeq != buf[i].storeSeq) buf[m++] = buf[i];
        return m;
    }

    /** 틱 목록 순서 비교용 순번(시험·단언용). */
    public static long orderKey(Entity e) { return e.storeSeq; }

    // ------------------------------------------------------------------ 상자 조회(바닐라 EntitySectionStorage.getEntities)

    /** 상자와 겹치는 엔티티를 바닐라 순서로(구역 범위는 x·z ±2, y -4..+0 넓힌다). */
    public void forEachIn(AABB box, Consumer<Entity> out) { forEachIn(box, null, out); }

    /** forEachIn 을 그 클래스 엔티티만(바닐라 EntityTypeTest — 구역의 클래스별 목록만 훑는다). */
    public void forEachIn(AABB box, Class<?> cls, Consumer<Entity> out) {
        int x0 = Entity.floor(box.minX() - 2.0) >> 4, y0 = Entity.floor(box.minY() - 4.0) >> 4, z0 = Entity.floor(box.minZ() - 2.0) >> 4;
        int x1 = Entity.floor(box.maxX() + 2.0) >> 4, y1 = Entity.floor(box.maxY() + 0.0) >> 4, z1 = Entity.floor(box.maxZ() + 2.0) >> 4;
        // TreeMap 순서(마스크된 z, y 순)를 유지하면서 칸마다 직접 조회한다(열 전체 스캔·목록 복사 없이).
        for (int sx = x0; sx <= x1; sx++) {
            for (int zi = 0, zn = z1 - z0; zi <= zn; zi++) {
                int sz = masked(z0, z1, zi);
                for (int yi = 0, yn = y1 - y0; yi <= yn; yi++) {
                    Section sec = section(Entity.sectionKey(sx, masked(y0, y1, yi), sz));
                    if (sec == null) continue;
                    ArrayList<Entity> hit = sec.hits(box, cls, null);
                    if (hit != null) for (Entity ent : hit) out.accept(ent);
                }
            }
        }
    }

    /**
     * {@link #forEachIn(AABB, Consumer)} 과 같은 엔티티를 순서 없이 훑는다. 상자가 커서 볼 구역이 엔티티보다 많으면 엔티티를 훑는다
     * (명령이 distance=..100000 처럼 아무 크기나 준다).
     */
    public void forEachInAnySize(AABB box, Consumer<Entity> out) {
        double x0 = Math.floor((box.minX() - 2.0) / 16), y0 = Math.floor((box.minY() - 4.0) / 16), z0 = Math.floor((box.minZ() - 2.0) / 16);
        double x1 = Math.floor((box.maxX() + 2.0) / 16), y1 = Math.floor(box.maxY() / 16), z1 = Math.floor((box.maxZ() + 2.0) / 16);
        if ((x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1) <= byId.size()) {
            forEachIn(box, out);
            return;
        }
        for (Entity e : byId.values()) {
            int sx = Entity.floor(e.x()) >> 4, sy = Entity.floor(e.y()) >> 4, sz = Entity.floor(e.z()) >> 4;
            if (sx >= x0 && sx <= x1 && sy >= y0 && sy <= y1 && sz >= z0 && sz <= z1 && e.boundingBox().intersects(box)) out.accept(e);
        }
    }

    /**
     * forEachIn 과 같은 순서로, 사본 없이 돈다(밀기용: 콜백이 저장소를 바꾸지 않아야 한다).
     */
    public void forEachInNoCopy(AABB box, Consumer<Entity> out) {
        int x0 = Entity.floor(box.minX() - 2.0) >> 4, y0 = Entity.floor(box.minY() - 4.0) >> 4, z0 = Entity.floor(box.minZ() - 2.0) >> 4;
        int x1 = Entity.floor(box.maxX() + 2.0) >> 4, y1 = Entity.floor(box.maxY() + 0.0) >> 4, z1 = Entity.floor(box.maxZ() + 2.0) >> 4;
        for (int sx = x0; sx <= x1; sx++) {
            for (int zi = 0, zn = z1 - z0; zi <= zn; zi++) {
                int sz = masked(z0, z1, zi);
                for (int yi = 0, yn = y1 - y0; yi <= yn; yi++) {
                    Section sec = section(Entity.sectionKey(sx, masked(y0, y1, yi), sz));
                    if (sec == null) continue;
                    int[] near = sec.near(box);
                    if (near == null) {
                        for (int i = sec.nextHit(0, box); i >= 0; i = sec.nextHit(i + 1, box)) out.accept(sec.all[i]);
                        continue;
                    }
                    for (int k = 1; k <= near[0]; k++) out.accept(sec.all[near[k]]);
                    sec.release(near);
                }
            }
        }
    }

    /** {@link #forEachPending} 의 새 훑기를 연다 — 모든 엔티티가 다시 남은 것이 된다. */
    public void beginPending() { pendingPass++; }

    private int pendingPass;

    /**
     * 이번 훑기({@link #beginPending})에서 아직 안 끝난 엔티티 중 {@link #forEachInNoCopy} 와 같은 것을 순서 없이. out 이 참을 돌려준 엔티티는 끝난 것이라 다음 상자부터
     * 나오지 않는다. 한곳에 몰린 플레이어마다 거의 같은 상자를 훑는 길(활성 범위: 높이가 월드 높이의 두 배)용 — 빈 구역 자리를 묻지 않고 있는 구역만 본다.
     * 훑기가 끝날 때까지 저장소를 바꾸면 안 된다.
     */
    public void forEachPending(AABB box, Predicate<Entity> out) {
        int x0 = Entity.floor(box.minX() - 2.0) >> 4, y0 = Entity.floor(box.minY() - 4.0) >> 4, z0 = Entity.floor(box.minZ() - 2.0) >> 4;
        int x1 = Entity.floor(box.maxX() + 2.0) >> 4, y1 = Entity.floor(box.maxY() + 0.0) >> 4, z1 = Entity.floor(box.maxZ() + 2.0) >> 4;
        forEachColumn(x0, x1, z0, z1, c -> {
            for (int s = 0; s < c.count; s++) {
                Section sec = c.sections[s];
                if ((sec.sy - y0 & 1048575) > y1 - y0) continue;   // 구역 키의 높이는 20비트로 돈다
                sec.visitPending(pendingPass, box, out);
            }
        });
    }

    /**
     * 폭발이 볼 엔티티: getEntities(except, box, 모두) 를 같은 순서로 훑되, 중심에서 발까지가 reach 를 넘는 것은 폭발이 아무 일도 하지 않으므로
     * (바닐라 Explosion.explode 의 거리 / reach > 1) 담지 않는다 — 부위를 따로 보는 엔더 드래곤만 거리와 상관없이 담는다. 거르기는 위치 배열만 읽는다.
     * buf 에 담고(모자라면 늘린 배열) 마지막 다음 자리를 null 로 둔다. 돌려준 배열은 부른 쪽이 다시 쓴다.
     * push(null 이면 없음): 아직 담은 것이 없는 동안 만난 "밀리기만 하는 점화된 TNT"({@link PrimedTnt#onlyPushedByBlast})는 담지 않고 바로 넘긴다
     * (저장소를 바꾸면 안 된다). 다른 엔티티가 하나라도 앞에 있으면 담아서 차례를 지킨다.
     */
    public Entity[] collectBlast(Entity except, AABB box, double cx, double cy, double cz, double reach, Entity[] buf, Consumer<PrimedTnt> push) {
        int x0 = Entity.floor(box.minX() - 2.0) >> 4, y0 = Entity.floor(box.minY() - 4.0) >> 4, z0 = Entity.floor(box.minZ() - 2.0) >> 4;
        int x1 = Entity.floor(box.maxX() + 2.0) >> 4, y1 = Entity.floor(box.maxY() + 0.0) >> 4, z1 = Entity.floor(box.maxZ() + 2.0) >> 4;
        double far = reach * reach * (1.0 + 1.0E-6);   // 반올림 여유 — 정확한 판정은 폭발이 다시 한다
        int n = 0;
        for (int sx = x0; sx <= x1; sx++) {
            for (int zi = 0; zi <= z1 - z0; zi++) {
                int sz = masked(z0, z1, zi);
                for (int yi = 0; yi <= y1 - y0; yi++) {
                    Section sec = section(Entity.sectionKey(sx, masked(y0, y1, yi), sz));
                    if (sec == null) continue;
                    double[] px = sec.xs, py = sec.ys, pz = sec.zs;
                    boolean dragons = sec.dragons > 0;
                    for (int i = 0, m = sec.size; i < m; i++) {
                        double dx = px[i] - cx, dy = py[i] - cy, dz = pz[i] - cz;
                        if (!(dx * dx + dy * dy + dz * dz <= far) && !(dragons && sec.all[i] instanceof EnderDragon)) continue;
                        Entity e = sec.all[i];
                        if (e == except) continue;
                        if (n == 0 && push != null && e instanceof PrimedTnt t && t.onlyPushedByBlast()) {
                            push.accept(t);
                        } else if (e.boundingBox().intersects(box)) {
                            if (n + 1 == buf.length) buf = java.util.Arrays.copyOf(buf, buf.length * 2);
                            buf[n++] = e;
                        }
                    }
                }
            }
        }
        buf[n] = null;
        return buf;
    }

    /** lo..hi 를 SectionPos.asLong 의 부호 없는 순서로 늘어놓은 k 번째: 0 을 가로지르면 0..hi 다음 lo..-1, 아니면 오름차순. */
    static int masked(int lo, int hi, int k) { return lo < 0 && hi >= 0 ? k <= hi ? k : lo + (k - hi - 1) : lo + k; }

    /** 그 청크(모든 높이)의 엔티티(구역 순·넣은 순). */
    public List<Entity> inChunk(int cx, int cz) {
        List<Entity> out = new ArrayList<>();
        long from = Entity.sectionKey(cx, 0, cz), to = Entity.sectionKey(cx, -1, cz);
        for (Section sec : sections.subMap(from, true, to, true).values()) sec.forEach(out::add);
        return out;
    }

    /** 바닐라 Level.getEntities 의 뒤쪽: 상자에 걸치고 주인이 except 가 아닌 드래곤 파트. */
    public void forEachDragonPart(AABB box, Entity except, Consumer<EnderDragonPart> out) {
        for (EnderDragon d : dragons) {
            if (d == except) continue;
            for (EnderDragonPart part : d.subEntities) if (part.boundingBox().intersects(box)) out.accept(part);
        }
    }

    public List<Entity> getEntities(Entity except, AABB box, Predicate<? super Entity> filter) {
        List<Entity> out = new ArrayList<>();
        forEachIn(box, e -> {
            if (e != except && (filter == null || filter.test(e))) out.add(e);
        });
        return out;
    }

    /** getEntities 와 같은 결과(순서까지)를 그 클래스·인터페이스의 구역 목록만 훑어 얻는다. cls 는 그 종류만 걸러내는 조건이어야 한다. */
    public List<Entity> getEntitiesOfType(Class<?> cls, AABB box, Predicate<? super Entity> filter) {
        List<Entity> out = new ArrayList<>();
        forEachIn(box, cls, e -> {
            if (cls.isInstance(e) && (filter == null || filter.test(e))) out.add(e);
        });
        return out;
    }

    @SuppressWarnings("unchecked")
    public <T extends Entity> List<T> getEntitiesOfClass(Class<T> cls, AABB box, Predicate<? super T> filter) {
        List<T> out = new ArrayList<>();
        forEachIn(box, cls, e -> {
            if (cls.isInstance(e) && (filter == null || filter.test((T) e))) out.add((T) e);
        });
        return out;
    }

    // ------------------------------------------------------------------ 합치기·나누기

    public void absorb(EntityStore other) {
        for (Entity e : other.byId.values()) {
            e.store = null;   // add 가 이쪽으로 다시 단다(같은 UUID 로 거부되면 어느 저장소에도 없다 — 옛 동작과 같은 뜻)
            add(e);
        }
        other.trackSlots.clear();
        other.usedSlots.clear();
        other.byId.clear();
        other.dragons.clear();
        other.byUuid.clear();
        other.mobs.clear();
        other.pathReach.changed();
        other.sections.clear();
        other.bySection.clear();
        other.byColumn.clear();
        java.util.Arrays.fill(other.columns, 0, other.columnCount, null);
        other.columnCount = 0;
    }

    /** 청크 조건에 맞는 엔티티를 target 으로 옮긴다. */
    public List<Entity> splitTo(EntityStore target, java.util.function.BiPredicate<Integer, Integer> inTarget) {
        List<Entity> moved = new ArrayList<>();
        for (Entity e : new ArrayList<>(byId.values())) {
            if (inTarget.test(e.chunkX(), e.chunkZ())) {
                remove(e);
                target.add(e);
                moved.add(e);
            }
        }
        return moved;
    }

    /** long 키 열린 주소 해시(구역 조회를 Long 상자 없이). */
    static final class LongMap<V> {
        private long[] keys = new long[16];
        private Object[] vals = new Object[16];
        private int size;

        private static int mix(long k) {
            long h = k * 0x9E3779B97F4A7C15L;
            return (int) (h ^ h >>> 32);
        }

        @SuppressWarnings("unchecked")
        V get(long k) {
            int m = keys.length - 1;
            for (int i = mix(k) & m; ; i = i + 1 & m) {
                Object v = vals[i];
                if (v == null) return null;
                if (keys[i] == k) return (V) v;
            }
        }

        void put(long k, V v) {
            if ((size + 1) * 2 > keys.length) grow();
            int m = keys.length - 1;
            for (int i = mix(k) & m; ; i = i + 1 & m) {
                if (vals[i] == null) { keys[i] = k; vals[i] = v; size++; return; }
                if (keys[i] == k) { vals[i] = v; return; }
            }
        }

        void remove(long k) {
            int m = keys.length - 1;
            int i = mix(k) & m;
            while (true) {
                if (vals[i] == null) return;
                if (keys[i] == k) break;
                i = i + 1 & m;
            }
            size--;
            // 뒤로 당기기(묘비 없이)
            for (int j = i + 1 & m; vals[j] != null; j = j + 1 & m) {
                int home = mix(keys[j]) & m;
                if ((j - home & m) >= (j - i & m)) {
                    keys[i] = keys[j];
                    vals[i] = vals[j];
                    i = j;
                }
            }
            vals[i] = null;
        }

        void clear() {
            java.util.Arrays.fill(vals, null);
            size = 0;
        }

        int size() { return size; }

        private void grow() {
            long[] ok = keys;
            Object[] ov = vals;
            keys = new long[ok.length * 2];
            vals = new Object[ok.length * 2];
            size = 0;
            for (int i = 0; i < ok.length; i++) {
                if (ov[i] != null) {
                    @SuppressWarnings("unchecked") V v = (V) ov[i];
                    put(ok[i], v);
                }
            }
        }
    }
}

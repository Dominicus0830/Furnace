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
     */
    static final class Section {
        /** 넣은 순서. 빠진 자리는 null(위치는 NaN — 어떤 거리 비교에도 걸리지 않는다). [0, size) 만 본다. */
        Entity[] all = new Entity[8];
        private double[] xs = new double[8], ys = new double[8], zs = new double[8];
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
            if (e instanceof EnderDragon) dragons++;
            for (int i = 0; i < classes.length; i++) if (classes[i].isInstance(e)) lists[i].add(e);
        }

        private void put(int i, Entity e) {
            all[i] = e;
            xs[i] = e.x();
            ys[i] = e.y();
            zs[i] = e.z();
            e.section = this;
            e.sectionSlot = i;
        }

        /** 빈 자리를 당겨 채우고, 그래도 절반 넘게 차 있으면 두 배로. */
        private void makeRoom() {
            Entity[] old = all;
            int n = size, cap = live * 2 > old.length ? old.length * 2 : old.length;
            if (cap != old.length) {
                all = new Entity[cap];
                xs = java.util.Arrays.copyOf(xs, cap);
                ys = java.util.Arrays.copyOf(ys, cap);
                zs = java.util.Arrays.copyOf(zs, cap);
            }
            int m = 0;
            for (int i = 0; i < n; i++) {
                Entity e = old[i];
                if (e == null) continue;
                all[m] = e;
                xs[m] = xs[i];
                ys[m] = ys[i];
                zs[m] = zs[i];
                e.sectionSlot = m++;
            }
            if (all == old) java.util.Arrays.fill(all, m, n, null);
            size = m;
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
            live--;
            if (live == 0) size = 0;
            if (e instanceof EnderDragon) dragons--;
            for (int k = 0; k < classes.length; k++) if (classes[k].isInstance(e)) lists[k].remove(e);
        }

        /** 자리 i 의 엔티티가 움직였다. */
        void position(int i, double x, double y, double z) {
            xs[i] = x;
            ys[i] = y;
            zs[i] = z;
        }

        /** 상자와 겹치는 그 클래스(null 이면 모두)의 엔티티를 넣은 순서로 out 에 더한다(null 이면 만든다). */
        ArrayList<Entity> hits(AABB box, Class<?> cls, ArrayList<Entity> out) {
            if (cls == null || cls.isAssignableFrom(Entity.class)) {
                for (int i = 0, n = size; i < n; i++) {
                    Entity e = all[i];
                    if (e != null && e.boundingBox().intersects(box)) (out == null ? out = new ArrayList<>(4) : out).add(e);
                }
                return out;
            }
            ArrayList<Entity> list = find(cls);
            for (int i = 0, n = list.size(); i < n; i++) {
                Entity e = list.get(i);
                if (e.boundingBox().intersects(box)) (out == null ? out = new ArrayList<>(4) : out).add(e);
            }
            return out;
        }

        void forEach(Consumer<Entity> out) {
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

    private Section sectionOrNew(long key) {
        Section s = bySection.get(key);
        if (s == null) {
            s = new Section();
            bySection.put(key, s);
            sections.put(key, s);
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

    /** contains 와 같은 답을 필드 하나로(추적 후보 거르기용). */
    public boolean holds(Entity e) { return e.store == this; }

    /** entityTickList.contains. */
    public boolean contains(Entity e) { return byId.get(e.id()) == e; }

    /** 넣는다. 같은 UUID 가 이미 있으면 넣지 않는다(바닐라 addEntityUuid). */
    public boolean add(Entity e) {
        if (byUuid.containsKey(e.uuid())) return false;
        Entity prev = byId.put(e.id(), e);
        e.storeSeq = prev != null ? prev.storeSeq : nextSeq++;   // 같은 id 키를 덮으면 LinkedHashMap 은 옛 자리를 지킨다
        if (prev != null && prev != e && prev.store == this) prev.store = null;
        e.store = this;
        modCount++;
        byUuid.put(e.uuid(), e);
        if (e instanceof Mob m) mobs.put(e.id(), m);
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
        if (e instanceof Mob) mobs.remove(e.id());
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
        }
    }

    /** 틱 목록 사본(넣은 순서) — 틱 중에 넣은 엔티티는 다음 틱부터 돈다. */
    public List<Entity> tickSnapshot() { return new ArrayList<>(byId.values()); }

    public Iterable<Entity> all() { return byId.values(); }

    /** 이 레벨의 몹(넣은 순서, 바닐라 navigatingMobs). 훑는 동안 넣거나 빼면 안 된다. */
    public java.util.Collection<Mob> mobs() { return mobs.values(); }

    /** 청크 열(cx, cz)의 구역 minSy..maxSy 에 든 엔티티를 훑는다(지워진 것 포함 — 부른 쪽이 거른다). 목록을 복사하지 않는다. */
    public void forEachInColumn(int cx, int cz, int minSy, int maxSy, Consumer<Entity> out) {
        for (int sy = minSy; sy <= maxSy; sy++) {
            Section sec = section(Entity.sectionKey(cx, sy, cz));
            if (sec == null) continue;
            sec.forEach(out);
        }
    }

    /**
     * 청크 열 cx0..cx1 × cz0..cz1 의 모든 높이 구역에 든 엔티티를 훑는다(지워진 것 포함, 순서 없음 — 부른 쪽이 orderAndDedupe 로 맞춘다).
     * x 마다 구역 TreeMap 의 한두 구간(z 가 0 을 가로지르면 둘)만 본다.
     */
    public void forEachInColumns(int cx0, int cx1, int cz0, int cz1, Consumer<Entity> out) {
        for (int sx = cx0; sx <= cx1; sx++) {
            if (cz0 < 0 && cz1 >= 0) {   // 마스크한 z 순서로는 [0..cz1] 과 [cz0..-1] 두 구간
                columnRange(sx, 0, cz1, out);
                columnRange(sx, cz0, -1, out);
            } else {
                columnRange(sx, cz0, cz1, out);
            }
        }
    }

    private void columnRange(int sx, int z0, int z1, Consumer<Entity> out) {
        long from = Entity.sectionKey(sx, 0, z0), to = Entity.sectionKey(sx, -1, z1);   // y 마스크 0 이 가장 작고 -1 이 가장 크다
        for (Section sec : sections.subMap(from, true, to, true).values()) {
            sec.forEach(out);
        }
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
        // 범위가 0 을 가로지르지 않으면 오름차순이 곧 마스크 순서라 배열을 만들지 않는다(X1: 깔때기·밀기 조회마다 할당하던 것).
        boolean wrapZ = z0 < 0 != z1 < 0, wrapY = y0 < 0 != y1 < 0;
        int[] zs = wrapZ ? maskedOrder(z0, z1, 4194303) : null, ys = wrapY ? maskedOrder(y0, y1, 1048575) : null;
        for (int sx = x0; sx <= x1; sx++) {
            for (int zi = 0, zn = wrapZ ? zs.length : z1 - z0 + 1; zi < zn; zi++) {
                int sz = wrapZ ? zs[zi] : z0 + zi;
                for (int yi = 0, yn = wrapY ? ys.length : y1 - y0 + 1; yi < yn; yi++) {
                    int sy = wrapY ? ys[yi] : y0 + yi;
                    Section sec = section(Entity.sectionKey(sx, sy, sz));
                    if (sec == null) continue;
                    ArrayList<Entity> hit = sec.hits(box, cls, null);
                    if (hit != null) for (Entity ent : hit) out.accept(ent);
                }
            }
        }
    }

    /**
     * forEachIn 과 같은 순서로, 사본 없이 돈다(밀기용: 콜백이 저장소를 바꾸지 않아야 한다).
     * 구역 범위가 한 부호 안이면 순서 배열도 만들지 않는다.
     */
    public void forEachInNoCopy(AABB box, Consumer<Entity> out) {
        int x0 = Entity.floor(box.minX() - 2.0) >> 4, y0 = Entity.floor(box.minY() - 4.0) >> 4, z0 = Entity.floor(box.minZ() - 2.0) >> 4;
        int x1 = Entity.floor(box.maxX() + 2.0) >> 4, y1 = Entity.floor(box.maxY() + 0.0) >> 4, z1 = Entity.floor(box.maxZ() + 2.0) >> 4;
        boolean wrapZ = z0 < 0 != z1 < 0, wrapY = y0 < 0 != y1 < 0;
        int[] zs = wrapZ ? maskedOrder(z0, z1, 4194303) : null, ys = wrapY ? maskedOrder(y0, y1, 1048575) : null;
        for (int sx = x0; sx <= x1; sx++) {
            for (int zi = 0, zn = wrapZ ? zs.length : z1 - z0 + 1; zi < zn; zi++) {
                int sz = wrapZ ? zs[zi] : z0 + zi;
                for (int yi = 0, yn = wrapY ? ys.length : y1 - y0 + 1; yi < yn; yi++) {
                    int sy = wrapY ? ys[yi] : y0 + yi;
                    Section sec = section(Entity.sectionKey(sx, sy, sz));
                    if (sec == null) continue;
                    for (int i = 0, n = sec.size; i < n; i++) {
                        Entity ent = sec.all[i];
                        if (ent != null && ent.boundingBox().intersects(box)) out.accept(ent);
                    }
                }
            }
        }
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
        int[] zs = z0 < 0 != z1 < 0 ? maskedOrder(z0, z1, 4194303) : null, ys = y0 < 0 != y1 < 0 ? maskedOrder(y0, y1, 1048575) : null;
        double far = reach * reach * (1.0 + 1.0E-6);   // 반올림 여유 — 정확한 판정은 폭발이 다시 한다
        int n = 0;
        for (int sx = x0; sx <= x1; sx++) {
            for (int zi = 0; zi <= z1 - z0; zi++) {
                int sz = zs != null ? zs[zi] : z0 + zi;
                for (int yi = 0; yi <= y1 - y0; yi++) {
                    Section sec = section(Entity.sectionKey(sx, ys != null ? ys[yi] : y0 + yi, sz));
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

    private static int[] maskedOrder(int lo, int hi, int mask) {
        int[] v = new int[hi - lo + 1];
        for (int i = 0; i < v.length; i++) v[i] = lo + i;
        boolean sorted = true;
        for (int i = 1; i < v.length; i++) if ((v[i] & mask) < (v[i - 1] & mask)) sorted = false;
        if (!sorted) {
            Integer[] boxed = new Integer[v.length];
            for (int i = 0; i < v.length; i++) boxed[i] = v[i];
            java.util.Arrays.sort(boxed, java.util.Comparator.comparingInt(t -> t & mask));
            for (int i = 0; i < v.length; i++) v[i] = boxed[i];
        }
        return v;
    }

    /** 그 청크(모든 높이)의 엔티티(구역 순·넣은 순). */
    public List<Entity> inChunk(int cx, int cz) {
        List<Entity> out = new ArrayList<>();
        long from = Entity.sectionKey(cx, 0, cz), to = Entity.sectionKey(cx, -1, cz);
        for (Section sec : sections.subMap(from, true, to, true).values()) sec.forEach(out::add);
        return out;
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
        other.byId.clear();
        other.byUuid.clear();
        other.mobs.clear();
        other.sections.clear();
        other.bySection.clear();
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

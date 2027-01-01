// 청크의 구조물 시작점·참조(바닐라 ChunkAccess.structureStarts / structuresRefences) — 질의용 압축 형태 + 청크 NBT `structures` 왕복.
package org.domi.furnace.server.world.gen.structure;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongFunction;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;

/**
 * 생성 경로: 이 청크가 시작점인 StructureStart(살아 있는 객체 — 저장할 때 조각 상자를 그때 값으로 쓴다)와,
 * 참조하는 시작점들의 기하(이 청크 기둥에 걸치는 조각만)를 생성 스레드에서 미리 만들어 둔다.
 * 불러온 경로: 원본 `structures` NBT 를 그대로 들고 있다가 다시 쓴다(손실 없음). 참조 시작점의 기하는
 * 처음 질의할 때 시작 청크(로드돼 있으면)에서 찾아 기억한다.
 * 참조 키는 바닐라 ChunkPos.asLong(x 아래 32비트, z 위 32비트).
 */
public final class ChunkStructures {

    public static final ChunkStructures EMPTY = new ChunkStructures(List.of(), new Ref[0], new LinkedHashMap<>(), null, new Ref[0]);

    /** 시작점 하나의 기하: 구조물 id, 시작 청크, adjustBoundingBox 적용 상자, 조각 상자들(6개씩). */
    public record Ref(String id, int chunkX, int chunkZ, int[] box, int[] pieces) {
        /** StructureStart.getBoundingBox().isInside(pos) */
        public boolean isInside(int x, int y, int z) { return inside(box, 0, x, y, z); }

        /** StructureManager.structureHasPieceAt — 조각 하나라도 pos 를 담는가. */
        public boolean hasPieceAt(int x, int y, int z) {
            for (int i = 0; i < pieces.length; i += 6) if (inside(pieces, i, x, y, z)) return true;
            return false;
        }

        private static boolean inside(int[] b, int o, int x, int y, int z) {
            return x >= b[o] && x <= b[o + 3] && z >= b[o + 2] && z <= b[o + 5] && y >= b[o + 1] && y <= b[o + 4];
        }

        /** 청크 기둥(cx,cz)에 걸치는 조각만 남긴 사본(그 청크 안 질의에는 이것으로 충분하다). */
        Ref clipTo(int cx, int cz) {
            int x0 = cx << 4, z0 = cz << 4, x1 = x0 + 15, z1 = z0 + 15;
            int n = 0;
            int[] tmp = new int[pieces.length];
            for (int i = 0; i < pieces.length; i += 6) {
                if (pieces[i + 3] >= x0 && pieces[i] <= x1 && pieces[i + 5] >= z0 && pieces[i + 2] <= z1) {
                    System.arraycopy(pieces, i, tmp, n, 6);
                    n += 6;
                }
            }
            return new Ref(id, chunkX, chunkZ, box, java.util.Arrays.copyOf(tmp, n));
        }
    }

    private final List<StructureStart> liveStarts;   // 생성 경로의 이 청크 시작점(저장용)
    private final Ref[] ownRefs;                     // 이 청크 시작점의 기하(다른 청크가 참조를 풀 때)
    private final Map<String, long[]> references;    // 구조물 id → 시작 청크(ChunkPos.asLong), 넣은 순서
    private final NbtCompound raw;                   // 불러온 원본(있으면 그대로 다시 쓴다)
    private final Map<String, NbtCompound> bukkitValues = new LinkedHashMap<>();   // 구조물 id → 시작점의 StructureBukkitValues(CraftGeneratedStructure PDC). 소유 스레드만
    private volatile Ref[] resolved;                 // 참조 시작점 기하(이 청크에 걸치는 조각만). null = 아직 못 풀었다
    private volatile StructureReferences store;      // 시작점 references 값(탐험 지도) — 저장할 때 쓴다

    private ChunkStructures(List<StructureStart> liveStarts, Ref[] ownRefs, Map<String, long[]> references, NbtCompound raw, Ref[] resolved) {
        this.liveStarts = liveStarts;
        this.ownRefs = ownRefs;
        this.references = references;
        this.raw = raw;
        this.resolved = resolved;
    }

    public static long chunkLong(int cx, int cz) { return (cx & 0xFFFFFFFFL) | (cz & 0xFFFFFFFFL) << 32; }

    /** 시작점의 현재 기하(조각 상자 값 복사). */
    public static Ref refOf(StructureStart s) {
        BoundingBox b = s.boundingBox();
        int[] box = {b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()};
        List<StructurePiece> ps = s.pieces();
        int[] pieces = new int[ps.size() * 6];
        for (int i = 0; i < ps.size(); i++) {
            BoundingBox p = ps.get(i).boundingBox();
            int o = i * 6;
            pieces[o] = p.minX(); pieces[o + 1] = p.minY(); pieces[o + 2] = p.minZ();
            pieces[o + 3] = p.maxX(); pieces[o + 4] = p.maxY(); pieces[o + 5] = p.maxZ();
        }
        return new Ref(s.structureId(), s.chunkX(), s.chunkZ(), box, pieces);
    }

    /**
     * 생성 직후(장식까지 끝난 뒤, 생성 스레드에서): own = 이 청크가 시작점인 것, nearby = 반경 8 청크 안의 시작점 후보.
     * 바닐라 ChunkGenerator.createReferences: 반경 8 안에서 adjustBoundingBox 상자가 청크의 xz 범위에 걸치는 시작점을 참조한다
     * (x 바깥 → z 안쪽 순서로 훑는다).
     */
    public static ChunkStructures generated(int cx, int cz, List<StructureStart> own, List<StructureStart> nearby) {
        int x0 = cx << 4, z0 = cz << 4, x1 = x0 + 15, z1 = z0 + 15;
        List<StructureStart> sorted = new ArrayList<>();
        for (StructureStart s : nearby) {
            if (Math.abs(s.chunkX() - cx) > 8 || Math.abs(s.chunkZ() - cz) > 8) continue;
            BoundingBox b = s.boundingBox();
            if (b.maxX() >= x0 && b.minX() <= x1 && b.maxZ() >= z0 && b.minZ() <= z1) sorted.add(s);
        }
        if (own.isEmpty() && sorted.isEmpty()) return EMPTY;
        sorted.sort(java.util.Comparator.comparingInt(StructureStart::chunkX).thenComparingInt(StructureStart::chunkZ));
        Map<String, List<Long>> refs = new LinkedHashMap<>();
        Ref[] res = new Ref[sorted.size()];
        for (int i = 0; i < sorted.size(); i++) {
            StructureStart s = sorted.get(i);
            refs.computeIfAbsent(s.structureId(), k -> new ArrayList<>()).add(chunkLong(s.chunkX(), s.chunkZ()));
            res[i] = refOf(s).clipTo(cx, cz);
        }
        Ref[] ownR = new Ref[own.size()];
        for (int i = 0; i < own.size(); i++) ownR[i] = refOf(own.get(i));
        return new ChunkStructures(List.copyOf(own), ownR, toArrays(refs), null, res);
    }

    private static Map<String, long[]> toArrays(Map<String, List<Long>> m) {
        Map<String, long[]> out = new LinkedHashMap<>();
        for (var e : m.entrySet()) out.put(e.getKey(), e.getValue().stream().mapToLong(Long::longValue).toArray());
        return out;
    }

    /**
     * 차원의 references 저장소에 잇는다(생성 직후·불러온 직후). 불러온 청크면 그 NBT 의 시작점 값을 저장소에 들인다.
     * 이 청크가 시작점인 것이 없으면 아무것도 하지 않는다(EMPTY 공유 객체도 그대로).
     */
    public ChunkStructures attach(StructureReferences refs) {
        if (refs == null || ownRefs.length == 0) return this;
        this.store = refs;
        for (Ref r : ownRefs) refs.seed(r.id(), r.chunkX(), r.chunkZ(), 0);   // 시작점이 있다는 것부터 알린다(만들기 전에 "없음"으로 적어 둔 값을 지운다)
        if (raw != null && raw.tags().get("starts") instanceof NbtCompound starts) {
            for (var e : starts.tags().entrySet()) {
                if (e.getValue() instanceof NbtCompound st && !"INVALID".equals(st.tags().get("id"))
                        && st.tags().get("references") instanceof Number n && n.intValue() > 0) {
                    refs.seed(e.getKey(), st.getIntOr0("ChunkX"), st.getIntOr0("ChunkZ"), n.intValue());
                }
            }
        }
        return this;
    }

    /** 이 청크가 시작점인 구조물들의 기하. */
    public Ref[] ownStarts() { return ownRefs; }

    /** Paper StructureStart.createTag 가 영속 데이터를 두는 이름. */
    private static final String VALUES = "StructureBukkitValues";
    /** 2026-12-22 까지 이 서버가 잘못 쓰던 이름 — 읽기만 한다. */
    private static final String OLD_VALUES = "BukkitValues";

    /** 이 청크가 시작점인 그 구조물의 저장 꼴(바닐라 StructureStart.createTag). 그런 유효한 시작점이 없으면 null. */
    public NbtCompound startNbt(String id) {
        for (Ref r : ownRefs) {
            if (r.id().equals(id)) return toNbt().getCompound("starts").getCompound(id);
        }
        return null;
    }

    /** 이 청크가 시작점인 그 구조물의 영속 데이터(없으면 만든다). 그 시작점이 없으면 null. 고친 뒤에는 청크를 바뀜으로 표시해야 저장된다. */
    public NbtCompound bukkitValuesOf(String id) {
        for (Ref r : ownRefs) if (r.id().equals(id)) return bukkitValues.computeIfAbsent(id, k -> new NbtCompound());
        return null;
    }

    /**
     * 이 청크가 시작점인 그 시작점의 바닐라 StructureStart.getReferences(): 저장할 때 쓰는 값과 같다(불러온 값과 탐험 지도가 올린 값 중 큰 것).
     */
    public int referencesOf(Ref start) {
        StructureReferences known = store;
        int k = known == null ? 0 : Math.max(0, known.knownOrMinus(start.id(), start.chunkX(), start.chunkZ()));
        if (raw != null && raw.tags().get("starts") instanceof NbtCompound ss && ss.tags().get(start.id()) instanceof NbtCompound st) {
            k = Math.max(k, st.getIntOr0("references"));
        }
        return k;
    }

    /** 구조물 id → 참조 시작 청크(ChunkPos.asLong). */
    public Map<String, long[]> references() { return references; }

    public boolean isEmpty() { return ownRefs.length == 0 && references.isEmpty(); }

    /**
     * 이 청크가 참조하는 시작점들(참조 순서). lookup: 시작 청크 ChunkPos.asLong → 그 청크의 ChunkStructures(로드 안 됐으면 null).
     * 생성 경로는 미리 풀려 있어 lookup 을 부르지 않는다.
     */
    public Ref[] referenced(LongFunction<ChunkStructures> lookup, int cx, int cz) {
        Ref[] r = resolved;
        if (r != null) return r;
        List<Ref> out = new ArrayList<>();
        boolean complete = true;
        for (var e : references.entrySet()) {
            for (long key : e.getValue()) {
                ChunkStructures start = lookup == null ? null : lookup.apply(key);
                if (start == null) { complete = false; continue; }
                for (Ref s : start.ownRefs) if (s.id().equals(e.getKey())) out.add(s.clipTo(cx, cz));
            }
        }
        r = out.toArray(new Ref[0]);
        if (complete) resolved = r;
        return r;
    }

    // ------------------------------------------------------------------ NBT

    /** 바닐라 StructureStart.createTag: 조각이 없으면(isValid 거짓) id 만 INVALID. */
    public static NbtCompound startNbt(StructureStart s, int references) {
        NbtCompound st = new NbtCompound();
        if (s.pieces().isEmpty()) {
            st.putString("id", "INVALID");
            return st;
        }
        st.putString("id", s.structureId());
        st.putInt("ChunkX", s.chunkX());
        st.putInt("ChunkZ", s.chunkZ());
        st.putInt("references", references);
        // 바닐라 PiecesContainer.save: 조각마다 StructurePiece.createTag(id·BB·O·GD·조각별 필드)
        NbtList children = new NbtList(NbtIo.TAG_COMPOUND);
        for (StructurePiece p : s.pieces()) children.add(p.save());
        st.putList("Children", children);
        return st;
    }

    /** 바닐라 SerializableChunkData 의 `structures` 컴파운드: {starts: {id: start}, References: {id: long[]}}. */
    public NbtCompound toNbt() {
        StructureReferences known = store;
        if (raw != null) {
            NbtCompound out = raw.copy();
            if (out.tags().get("starts") instanceof NbtCompound ss) {
                for (var e : ss.tags().entrySet()) {
                    if (!(e.getValue() instanceof NbtCompound st) || "INVALID".equals(st.tags().get("id"))) continue;
                    NbtCompound v = bukkitValues.get(e.getKey());
                    st.tags().remove(OLD_VALUES);
                    if (v != null && !v.tags().isEmpty()) st.putCompound(VALUES, v.copy());
                    else st.tags().remove(VALUES);
                }
            }
            // 불러온 뒤 탐험 지도가 올린 references 를 시작점 NBT 에 반영한다
            if (known != null && out.tags().get("starts") instanceof NbtCompound starts) {
                for (var e : starts.tags().entrySet()) {
                    if (!(e.getValue() instanceof NbtCompound st) || "INVALID".equals(st.tags().get("id"))) continue;
                    int k = known.knownOrMinus(e.getKey(), st.getIntOr0("ChunkX"), st.getIntOr0("ChunkZ"));
                    if (k > st.getIntOr0("references")) st.putInt("references", k);
                }
            }
            return out;
        }
        NbtCompound root = new NbtCompound();
        NbtCompound starts = new NbtCompound();
        for (StructureStart s : liveStarts) {
            NbtCompound st = startNbt(s, known == null ? 0 : Math.max(0, known.knownOrMinus(s.structureId(), s.chunkX(), s.chunkZ())));
            NbtCompound bv = bukkitValues.get(s.structureId());
            if (bv != null && !bv.tags().isEmpty()) st.putCompound(VALUES, bv.copy());
            starts.putCompound(s.structureId(), st);
        }
        root.putCompound("starts", starts);
        NbtCompound refs = new NbtCompound();
        for (var e : references.entrySet()) if (e.getValue().length > 0) refs.putLongArray(e.getKey(), e.getValue().clone());
        root.putCompound("References", refs);
        return root;
    }

    /** 청크 NBT `structures` 를 읽는다(바닐라 형식). 원본은 그대로 보존한다. */
    public static ChunkStructures fromNbt(NbtCompound structures) {
        if (structures == null) return EMPTY;
        List<Ref> own = new ArrayList<>();
        if (structures.tags().get("starts") instanceof NbtCompound starts) {
            for (var e : starts.tags().entrySet()) {
                if (!(e.getValue() instanceof NbtCompound st)) continue;
                Ref r = parseStart(e.getKey(), st);
                if (r != null) own.add(r);
            }
        }
        Map<String, long[]> refs = new LinkedHashMap<>();
        if (structures.tags().get("References") instanceof NbtCompound rc) {
            for (var e : rc.tags().entrySet()) {
                if (e.getValue() instanceof long[] a && a.length > 0) refs.put(e.getKey(), a.clone());
            }
        }
        if (own.isEmpty() && refs.isEmpty()) return EMPTY;   // 대부분의 청크 — 원본은 저장할 때도 쓰지 않는다(ChunkSnapshot.forSave)
        ChunkStructures cs = new ChunkStructures(List.of(), own.toArray(new Ref[0]), refs, structures.copy(), refs.isEmpty() ? new Ref[0] : null);
        if (structures.tags().get("starts") instanceof NbtCompound starts) {
            for (Ref r : cs.ownRefs) {
                if (!(starts.tags().get(r.id()) instanceof NbtCompound st)) continue;
                if ((st.contains(VALUES) ? st.tags().get(VALUES) : st.tags().get(OLD_VALUES)) instanceof NbtCompound bv) cs.bukkitValues.put(r.id(), bv.copy());
            }
        }
        return cs;
    }

    /** StructureStart.loadStaticStart 의 기하 부분: INVALID 이거나 조각이 없으면 null(isValid=false). */
    private static Ref parseStart(String key, NbtCompound st) {
        String id = st.tags().get("id") instanceof String s ? s : key;
        if ("INVALID".equals(id)) return null;
        if (!(st.tags().get("Children") instanceof NbtList children)) return null;
        int[] pieces = new int[children.size() * 6];
        int n = 0;
        for (Object o : children.items()) {
            if (o instanceof NbtCompound c && c.tags().get("BB") instanceof int[] bb && bb.length == 6) {
                // BoundingBox 코덱: min/max 순서가 뒤집혀 있어도 바로잡는다
                pieces[n] = Math.min(bb[0], bb[3]); pieces[n + 1] = Math.min(bb[1], bb[4]); pieces[n + 2] = Math.min(bb[2], bb[5]);
                pieces[n + 3] = Math.max(bb[0], bb[3]); pieces[n + 4] = Math.max(bb[1], bb[4]); pieces[n + 5] = Math.max(bb[2], bb[5]);
                n += 6;
            }
        }
        if (n == 0) return null;
        pieces = java.util.Arrays.copyOf(pieces, n);
        int[] box = {pieces[0], pieces[1], pieces[2], pieces[3], pieces[4], pieces[5]};
        for (int i = 6; i < n; i += 6) {
            for (int k = 0; k < 3; k++) {
                box[k] = Math.min(box[k], pieces[i + k]);
                box[k + 3] = Math.max(box[k + 3], pieces[i + k + 3]);
            }
        }
        // Structure.adjustBoundingBox: terrain_adaptation 이 none 이 아니면 12 늘린다
        if (!"none".equals(StructureRegistry.terrainAdaptationOf(id))) {
            for (int k = 0; k < 3; k++) { box[k] -= 12; box[k + 3] += 12; }
        }
        return new Ref(id, st.getIntOr0("ChunkX"), st.getIntOr0("ChunkZ"), box, pieces);
    }
}

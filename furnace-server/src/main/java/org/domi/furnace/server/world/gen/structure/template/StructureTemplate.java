// 바닐라 StructureTemplate 포팅 — .nbt 템플릿 로드(팔레트·블록 정렬), 좌표 변환, 월드에 배치.
package org.domi.furnace.server.world.gen.structure.template;

import org.domi.furnace.api.GameVersion;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.world.BlockAttrs;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.ChunkSnapshot;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate")
public final class StructureTemplate {

    /** 리소스에 없는 템플릿 — 구조물 생성은 건너뛴다(자료 보충 필요). */
    public static final class MissingTemplateException extends IllegalArgumentException {
        public MissingTemplateException(String id) { super("Structure template not found: " + id); }
    }


    /** 템플릿 안 블록 하나. 좌표는 템플릿 로컬. */
    public record BlockInfo(int x, int y, int z, int state, NbtCompound nbt) {}

    public record EntityInfo(double x, double y, double z, int bx, int by, int bz, NbtCompound nbt) {}

    /** 템플릿 칸의 사용자 블록 표시(공개 API CustomBlocks). row 는 CustomBlockEntry.write 꼴 — 고치지 않는다. */
    public record CustomBlock(int x, int y, int z, NbtCompound row) {}

    // 바닐라 템플릿은 fillFromWorld 가 제자리에서 고치는 객체다(Bukkit Structure#fill·구조물 블록 저장이 저장소의 같은 템플릿을 바꾼다) — fillWith 만 바꾼다
    public int sizeX, sizeY, sizeZ;
    private List<List<BlockInfo>> palettes;
    private List<EntityInfo> entities;
    /** Paper StructureTemplate.persistentDataContainer — 플러그인 영속 데이터(BukkitValues). 이 객체로 잠그고 고친다. */
    private final NbtCompound bukkitValues = new NbtCompound();

    /** 사용자 블록 표시(보통 비어 있다). 파일에는 청크와 같이 BukkitValues 의 {@link ChunkSnapshot#CUSTOM_BLOCKS_KEY} 로 — Paper 는 보관하고 바닐라는 무시한다. */
    private List<CustomBlock> customBlocks = List.of();

    /** 바닐라 StructureTemplate.author(처음 값도 바닐라 "?") — 파일에는 저장되지 않는다(구조물 블록의 작성자 칸 전달용). */
    private volatile String author = "?";

    private StructureTemplate(int sx, int sy, int sz, List<List<BlockInfo>> palettes, List<EntityInfo> entities) {
        this.sizeX = sx;
        this.sizeY = sy;
        this.sizeZ = sz;
        this.palettes = palettes;
        this.entities = entities;
    }

    /** 아직 아무것도 채우지 않은 템플릿(바닐라 new StructureTemplate()) — 크기 0, 팔레트 없음. */
    public static StructureTemplate empty() { return new StructureTemplate(0, 0, 0, List.of(), List.of()); }

    /**
     * 월드에서 읽어 만든 템플릿(바닐라 fillFromWorld 의 결과). blocks 는 이미 저장 순서(꽉 찬 블록 → 그 밖 → 블록 엔티티 있는 블록)로 정렬돼 있어야 한다.
     * 팔레트는 하나.
     */
    public static StructureTemplate ofWorld(int sx, int sy, int sz, List<BlockInfo> blocks, List<EntityInfo> entities) {
        return new StructureTemplate(sx, sy, sz, List.of(List.copyOf(blocks)), List.copyOf(entities));
    }

    /** {@link #ofWorld} 에 사용자 블록 표시를 더한 것. */
    public static StructureTemplate ofWorld(int sx, int sy, int sz, List<BlockInfo> blocks, List<EntityInfo> entities, List<CustomBlock> customBlocks) {
        StructureTemplate t = ofWorld(sx, sy, sz, blocks, entities);
        t.customBlocks = List.copyOf(customBlocks);
        return t;
    }

    public List<CustomBlock> customBlocks() { return customBlocks; }

    /** 지금 내용을 뜬 것(목록은 바뀌지 않는 것을 함께 쓴다) — {@link #fillWith} 가 이 객체를 고쳐도 그대로다. 생성 스레드가 쓴다. */
    public synchronized StructureTemplate snapshot() {
        StructureTemplate t = new StructureTemplate(sizeX, sizeY, sizeZ, palettes, entities);
        t.author = author;
        t.customBlocks = customBlocks;
        return t;
    }

    /** 팔레트 하나만 남긴 보기(같은 칸 목록을 공유) — 팔레트 번호를 골라 놓을 때. 번호가 범위 밖이면 IndexOutOfBoundsException. */
    public StructureTemplate onlyPalette(int index) {
        StructureTemplate t = new StructureTemplate(sizeX, sizeY, sizeZ, List.of(palettes.get(index)), entities);
        t.author = author;
        t.customBlocks = customBlocks;
        return t;
    }

    /**
     * 바닐라 fillFromWorld 가 this 를 고치는 것처럼 filled(fillFromWorld 결과)의 크기·팔레트·엔티티로 갈아 끼운다. 작성자·영속 데이터는 그대로다
     * (바닐라 fillFromWorld 는 둘을 건드리지 않는다).
     */
    public synchronized void fillWith(StructureTemplate filled) {
        this.palettes = filled.palettes;
        this.entities = filled.entities;
        this.customBlocks = filled.customBlocks;
        this.sizeX = filled.sizeX;
        this.sizeY = filled.sizeY;
        this.sizeZ = filled.sizeZ;
        blocksByName.clear();
        fills++;
        TemplateManager.changed();
    }

    /** {@link #fillWith} 를 부른 횟수(이 객체의 잠금 안에서만 는다). */
    private volatile int fills;

    /** 내용을 다른 템플릿의 것으로 통째로 바꾼다({@link #fillWith} + 영속 데이터). 작성자는 그대로다. */
    public void rewrite(StructureTemplate from) {
        fillWith(from);
        synchronized (bukkitValues) {
            bukkitValues.tags().clear();
            bukkitValues.tags().putAll(from.bukkitValues.tags());
        }
    }

    /** 내용의 번호: 갈아 끼운 횟수와 작성자·영속 데이터의 값. */
    public long version() {
        int values = author.hashCode();
        synchronized (bukkitValues) {
            if (!bukkitValues.tags().isEmpty()) {
                try {
                    var bytes = new java.io.ByteArrayOutputStream();
                    NbtIo.write(new java.io.DataOutputStream(bytes), bukkitValues, "");
                    values = 31 * values + java.util.Arrays.hashCode(bytes.toByteArray());
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }
        }
        return ((long) fills << 32) | (values & 0xFFFFFFFFL);
    }

    /** 영속 데이터(BukkitValues) compound — 읽고 쓸 때 이 객체로 잠근다. */
    public NbtCompound bukkitValues() { return bukkitValues; }

    public String author() { return author; }

    public void author(String a) { this.author = a; }

    public List<List<BlockInfo>> palettes() { return palettes; }

    /** 바닐라 Palette.blocks(Block) 캐시 — 팔레트별 특정 블록(예: jigsaw) 칸만 원래 순서대로. 템플릿은 스레드 공유라 동시 맵. */
    private final java.util.concurrent.ConcurrentHashMap<String, List<BlockInfo>> blocksByName = new java.util.concurrent.ConcurrentHashMap<>();

    public List<BlockInfo> blocksNamed(int paletteIndex, String blockName, BlockStateTable table) {
        return blocksByName.computeIfAbsent(paletteIndex + "|" + blockName, k -> {
            List<BlockInfo> out = new java.util.ArrayList<>();
            for (BlockInfo info : palettes.get(paletteIndex)) if (table.name(info.state()).equals(blockName)) out.add(info);
            return List.copyOf(out);
        });
    }

    public List<EntityInfo> entities() { return entities; }

    /** 바닐라 getSize(rotation) — 90도 회전이면 x/z 교환. */
    public int sizeX(int rotation) {
        return (rotation == BlockStateTable.ROT_CW90 || rotation == BlockStateTable.ROT_CCW90) ? sizeZ : sizeX;
    }

    public int sizeZ(int rotation) {
        return (rotation == BlockStateTable.ROT_CW90 || rotation == BlockStateTable.ROT_CCW90) ? sizeX : sizeZ;
    }

    // ------------------------------------------------------------------ 로드

    public static StructureTemplate load(BlockRegistry registry, String id) {
        String path = id.startsWith("minecraft:") ? id.substring("minecraft:".length()) : id;
        String res = "worldgen/" + GameVersion.RESOURCE_TAG + "/structure/" + path + ".nbt";
        try (InputStream in = StructureTemplate.class.getClassLoader().getResourceAsStream(res)) {
            // 바닐라 StructureTemplateManager.getOrCreate: 없는 템플릿은 빈 템플릿(크기 0, 팔레트 없음)으로 대신한다
            // (예: 1.21.1 ancient_city/walls/no_corners 풀이 가리키는 intact_horizontal_wall_stairs_5 는 jar 에 없다).
            if (in == null) return new StructureTemplate(0, 0, 0, List.of(), List.of());
            return fromNbt(registry, NbtIo.readGzip(in));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static StructureTemplate fromNbt(BlockRegistry registry, NbtCompound root) {
        // 바닐라 getList("size", 3).getInt(i): 없거나 종류가 다르면 0
        NbtList size = root.getList("size", NbtIo.TAG_INT);
        int sx = intAt(size, 0), sy = intAt(size, 1), sz = intAt(size, 2);
        NbtList blocks = root.getList("blocks");
        List<List<BlockInfo>> palettes = new ArrayList<>();
        BlockAttrs attrs = BlockAttrs.get();
        if (root.contains("palettes")) {
            NbtList ps = root.getList("palettes");
            for (int i = 0; i < ps.size(); i++) palettes.add(loadPalette(registry, attrs, (NbtList) ps.get(i), blocks));
        } else {
            palettes.add(loadPalette(registry, attrs, root.getList("palette"), blocks));
        }
        List<EntityInfo> entities = new ArrayList<>();
        if (root.contains("entities")) {
            NbtList es = root.getList("entities");
            for (int i = 0; i < es.size(); i++) {
                NbtCompound e = (NbtCompound) es.get(i);
                if (!e.contains("nbt")) continue;
                NbtList pos = (NbtList) e.tags().get("pos");
                NbtList bpos = (NbtList) e.tags().get("blockPos");
                entities.add(new EntityInfo((Double) pos.get(0), (Double) pos.get(1), (Double) pos.get(2),
                    (Integer) bpos.get(0), (Integer) bpos.get(1), (Integer) bpos.get(2), e.getCompound("nbt")));
            }
        }
        StructureTemplate t = new StructureTemplate(sx, sy, sz, palettes, entities);
        // Paper load: BukkitValues 가 compound 면 영속 데이터로 싣는다
        if (root.tags().get("BukkitValues") instanceof NbtCompound pdc) t.bukkitValues.tags().putAll(pdc.copy().tags());
        if (t.bukkitValues.tags().remove(ChunkSnapshot.CUSTOM_BLOCKS_KEY) instanceof NbtList marks) t.customBlocks = readCustomBlocks(marks);
        return t;
    }

    private static List<CustomBlock> readCustomBlocks(NbtList list) {
        List<CustomBlock> out = new ArrayList<>();
        for (Object o : list.items()) {
            if (!(o instanceof NbtCompound c) || !(c.tags().get("pos") instanceof int[] p) || p.length != 3) continue;
            NbtCompound row = c.copy();
            row.tags().remove("pos");
            out.add(new CustomBlock(p[0], p[1], p[2], row));
        }
        return List.copyOf(out);
    }

    private static int intAt(NbtList l, int i) { return i < l.size() && l.get(i) instanceof Integer v ? v : 0; }

    private static List<BlockInfo> loadPalette(BlockRegistry registry, BlockAttrs attrs, NbtList palette, NbtList blocks) {
        int[] states = new int[palette.size()];
        for (int i = 0; i < states.length; i++) {
            NbtCompound e = (NbtCompound) palette.get(i);
            String name = e.getString("Name");
            Map<String, String> props = new TreeMap<>();
            if (e.contains("Properties")) {
                for (Map.Entry<String, Object> p : e.getCompound("Properties").tags().entrySet()) props.put(p.getKey(), (String) p.getValue());
            }
            int id = registry.exactStateId(org.domi.furnace.server.world.BlockStateKey.of(name, props));
            if (id < 0) id = registry.stateIdOrAir(name);
            states[i] = id;
        }
        List<BlockInfo> full = new ArrayList<>(), withNbt = new ArrayList<>(), other = new ArrayList<>();
        for (int i = 0; i < blocks.size(); i++) {
            NbtCompound b = (NbtCompound) blocks.get(i);
            NbtList pos = b.getList("pos");
            int state = states[b.getInt("state")];
            NbtCompound nbt = b.contains("nbt") ? b.getCompound("nbt") : null;
            BlockInfo info = new BlockInfo((Integer) pos.get(0), (Integer) pos.get(1), (Integer) pos.get(2), state, nbt);
            if (nbt != null) withNbt.add(info);
            else if (isFullCube(attrs, state)) full.add(info);
            else other.add(info);
        }
        Comparator<BlockInfo> order = Comparator.<BlockInfo>comparingInt(BlockInfo::y).thenComparingInt(BlockInfo::x).thenComparingInt(BlockInfo::z);
        full.sort(order);
        other.sort(order);
        withNbt.sort(order);
        List<BlockInfo> all = new ArrayList<>(full.size() + other.size() + withNbt.size());
        all.addAll(full);
        all.addAll(other);   // 바닐라 buildInfoLists: 꽉 찬 블록 → 그 밖 → NBT 블록
        all.addAll(withNbt);
        return all;
    }

    /**
     * 바닐라 fillFromWorld 의 분류·정렬: NBT 가 있으면 NBT 목록, 아니면 꽉 찬 블록이면 첫 목록, 아니면 그 밖 목록. 각각 y → x → z 로 정렬한 뒤
     * 꽉 찬 블록 → 그 밖 → NBT 순으로 잇는다(loadPalette 와 같은 순서).
     */
    public static List<BlockInfo> orderForSave(List<BlockInfo> infos) {
        BlockAttrs attrs = BlockAttrs.get();
        List<BlockInfo> full = new ArrayList<>(), withNbt = new ArrayList<>(), other = new ArrayList<>();
        for (BlockInfo info : infos) {
            if (info.nbt() != null) withNbt.add(info);
            else if (isFullCube(attrs, info.state())) full.add(info);
            else other.add(info);
        }
        Comparator<BlockInfo> order = Comparator.<BlockInfo>comparingInt(BlockInfo::y).thenComparingInt(BlockInfo::x).thenComparingInt(BlockInfo::z);
        full.sort(order);
        other.sort(order);
        withNbt.sort(order);
        List<BlockInfo> all = new ArrayList<>(infos.size());
        all.addAll(full);
        all.addAll(other);
        all.addAll(withNbt);
        return all;
    }

    /** 바닐라 DataVersion(1.21.1). */
    public static final int DATA_VERSION = GameVersion.DATA_VERSION;

    /**
     * 바닐라 StructureTemplate.save: 팔레트가 하나면 palette, 여럿이면 palettes. 칸은 첫 팔레트 순서대로 {pos, state, nbt?}, 상태 번호는 첫 팔레트에서
     * 처음 나온 순서. 팔레트가 비면 빈 blocks·palette. 끝에 entities·size·DataVersion.
     */
    public NbtCompound toNbt(BlockStateTable table) {
        NbtCompound root = new NbtCompound();
        if (palettes.isEmpty()) {
            root.putList("blocks", new NbtList(org.domi.furnace.server.net.io.nbt.NbtIo.TAG_COMPOUND));
            root.putList("palette", new NbtList(org.domi.furnace.server.net.io.nbt.NbtIo.TAG_COMPOUND));
        } else {
            List<BlockInfo> first = palettes.get(0);
            List<java.util.LinkedHashMap<Integer, Integer>> ids = new ArrayList<>();   // 팔레트별 상태 → 번호(처음 나온 순서)
            for (int i = 0; i < palettes.size(); i++) ids.add(new java.util.LinkedHashMap<>());
            NbtList blocks = new NbtList(org.domi.furnace.server.net.io.nbt.NbtIo.TAG_COMPOUND);
            java.util.Map<Integer, Integer> firstIds = ids.get(0);
            for (int i = 0; i < first.size(); i++) {
                BlockInfo info = first.get(i);
                NbtCompound b = new NbtCompound();
                b.putList("pos", intList(info.x(), info.y(), info.z()));
                Integer id = firstIds.get(info.state());
                if (id == null) {
                    id = firstIds.size();
                    firstIds.put(info.state(), id);
                }
                b.putInt("state", id);
                if (info.nbt() != null) b.putCompound("nbt", info.nbt());
                blocks.add(b);
                for (int p = 1; p < palettes.size(); p++) ids.get(p).put(palettes.get(p).get(i).state(), id);
            }
            root.putList("blocks", blocks);
            if (palettes.size() == 1) {
                root.putList("palette", paletteNbt(table, firstIds));
            } else {
                NbtList all = new NbtList(org.domi.furnace.server.net.io.nbt.NbtIo.TAG_LIST);
                for (var m : ids) all.add(paletteNbt(table, m));
                root.putList("palettes", all);
            }
        }
        NbtList es = new NbtList(org.domi.furnace.server.net.io.nbt.NbtIo.TAG_COMPOUND);
        for (EntityInfo e : entities) {
            NbtCompound c = new NbtCompound();
            NbtList pos = new NbtList(org.domi.furnace.server.net.io.nbt.NbtIo.TAG_DOUBLE);
            pos.add(e.x()); pos.add(e.y()); pos.add(e.z());
            c.putList("pos", pos);
            c.putList("blockPos", intList(e.bx(), e.by(), e.bz()));
            if (e.nbt() != null) c.putCompound("nbt", e.nbt());
            es.add(c);
        }
        root.putList("entities", es);
        root.putList("size", intList(sizeX, sizeY, sizeZ));
        synchronized (bukkitValues) {
            NbtCompound values = bukkitValues.copy();
            if (!customBlocks.isEmpty()) {
                NbtList marks = new NbtList(NbtIo.TAG_COMPOUND);
                for (CustomBlock c : customBlocks) {
                    NbtCompound row = new NbtCompound();
                    row.putIntArray("pos", new int[] {c.x(), c.y(), c.z()});
                    row.tags().putAll(c.row().copy().tags());
                    marks.add(row);
                }
                values.putList(ChunkSnapshot.CUSTOM_BLOCKS_KEY, marks);
            }
            if (!values.tags().isEmpty()) root.putCompound("BukkitValues", values);   // Paper save: 비어 있지 않을 때만
        }
        root.putInt("DataVersion", DATA_VERSION);
        return root;
    }

    private static NbtList intList(int... v) {
        NbtList l = new NbtList(org.domi.furnace.server.net.io.nbt.NbtIo.TAG_INT);
        for (int i : v) l.add(i);
        return l;
    }

    /** 번호 순서(맵 삽입 순서)대로 {Name, Properties?}. */
    private static NbtList paletteNbt(BlockStateTable table, java.util.Map<Integer, Integer> ids) {
        NbtList out = new NbtList(org.domi.furnace.server.net.io.nbt.NbtIo.TAG_COMPOUND);
        for (int state : ids.keySet()) {
            NbtCompound e = new NbtCompound();
            String key = table.key(state);
            int sc = key.indexOf(';');
            e.putString("Name", sc < 0 ? key : key.substring(0, sc));
            if (sc >= 0) {
                NbtCompound props = new NbtCompound();
                for (String kv : key.substring(sc + 1).split(",")) {
                    int eq = kv.indexOf('=');
                    props.putString(kv.substring(0, eq), kv.substring(eq + 1));
                }
                e.putCompound("Properties", props);
            }
            out.add(e);
        }
        return out;
    }

    /** 바닐라: !block.hasDynamicShape() && state.isCollisionShapeFullBlock — 충돌 모양의 6면이 모두 가득인 블록으로 근사. */
    private static boolean isFullCube(BlockAttrs attrs, int state) {
        for (int d = 0; d < 6; d++) if (!attrs.isCollisionFaceFull(state, d)) return false;
        return true;
    }

    // ------------------------------------------------------------------ 좌표 변환

    /** 바닐라 StructureTemplate.transform(pos, mirror, rotation, pivot) — 결과를 {x,y,z}로. */
    public static int[] transform(int x, int y, int z, int mirror, int rotation, int pivotX, int pivotZ) {
        boolean changed = true;
        switch (mirror) {
            case BlockStateTable.LEFT_RIGHT -> z = -z;
            case BlockStateTable.FRONT_BACK -> x = -x;
            default -> changed = false;
        }
        switch (rotation) {
            case BlockStateTable.ROT_CCW90:
                return new int[]{pivotX - pivotZ + z, y, pivotX + pivotZ - x};
            case BlockStateTable.ROT_CW90:
                return new int[]{pivotX + pivotZ - z, y, pivotZ - pivotX + x};
            case BlockStateTable.ROT_CW180:
                return new int[]{pivotX + pivotX - x, y, pivotZ + pivotZ - z};
            default:
                return new int[]{x, y, z};
        }
    }

    /** 바닐라 getZeroPositionWithTransform(pos, mirror, rotation, sizeX, sizeZ). */
    public static int[] zeroPositionWithTransform(int px, int py, int pz, int mirror, int rotation, int sizeX, int sizeZ) {
        int sx = sizeX - 1;
        int sz = sizeZ - 1;
        int i = mirror == BlockStateTable.FRONT_BACK ? sx : 0;
        int j = mirror == BlockStateTable.LEFT_RIGHT ? sz : 0;
        return switch (rotation) {
            case BlockStateTable.ROT_CCW90 -> new int[]{px + j, py, pz + sx - i};
            case BlockStateTable.ROT_CW90 -> new int[]{px + sz - j, py, pz + i};
            case BlockStateTable.ROT_CW180 -> new int[]{px + sx - i, py, pz + sz - j};
            default -> new int[]{px + i, py, pz + j};
        };
    }

    /** 바닐라 getBoundingBox(origin, rotation, pivot, mirror) — {minX,minY,minZ,maxX,maxY,maxZ}. */
    public int[] boundingBox(int ox, int oy, int oz, int rotation, int pivotX, int pivotZ, int mirror) {
        int[] a = transform(0, 0, 0, mirror, rotation, pivotX, pivotZ);
        int[] b = transform(sizeX - 1, sizeY - 1, sizeZ - 1, mirror, rotation, pivotX, pivotZ);
        return new int[]{
            Math.min(a[0], b[0]) + ox, Math.min(a[1], b[1]) + oy, Math.min(a[2], b[2]) + oz,
            Math.max(a[0], b[0]) + ox, Math.max(a[1], b[1]) + oy, Math.max(a[2], b[2]) + oz};
    }
}

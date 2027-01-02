// ChunkColumn ↔ 바닐라 1.21.1 Anvil 청크 NBT(ChunkSerializer 형식).
// - 섹션: block_states/biomes 팰릿(첫 등장 순) + 바닐라 비트 수(블록 max(4, ceillog2), 바이옴 ceillog2)
// - 높이맵 4종, 상자는 바닐라 형식(id·Items{Slot,id,count}), 생성된 미지원 블록 엔티티·엔티티는 NBT 그대로 보존
// - 모르는 최상위 키(structures·틱 목록·다른 서버 확장 등)는 읽은 값을 그대로 되돌려 쓴다
// - 완성되지 않은(Status ≠ full) 청크는 읽지 않고 null — 호출 측이 새로 생성한다
// 빛: 있으면 isLightOn=1 과 섹션 SkyLight·BlockLight(모두 0 인 층은 뺀다)와 furnace:light_version 을 쓴다. 읽을 때는 이 표시가 맞는
// (Furnace 가 쓴) 빛과 Paper 가 자기 표시(starlight.light_version)를 달아 쓴 빛만 믿고, 나머지 청크의 빛은 버리고 다시 계산한다(T-012).
package org.domi.furnace.server.world.anvil;

import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.i18n.Lang;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.world.BitStorage;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.ChestBlockEntity;
import org.domi.furnace.server.world.ChunkColumn;
import org.domi.furnace.server.world.HeightmapType;
import org.domi.furnace.server.world.ChunkSection;
import org.domi.furnace.server.world.ChunkSnapshot;
import org.domi.furnace.server.world.FirstSeenIndex;
import org.domi.furnace.server.world.ItemRegistry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.LongSupplier;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.chunk.storage.ChunkSerializer")
public final class AnvilChunkCodec {

    public static final int DATA_VERSION = GameVersion.DATA_VERSION;
    private static final String LEGACY_CHEST_ID = "furnace:chest"; // 초기 Furnace 자체 형식(읽기 호환)
    /** 바닐라 아이템 NBT 에 실을 수 없는 Furnace 컴포넌트 패치 바이트(네트워크 인코딩) — 바닐라는 모르는 키를 무시한다. */
    private static final String FURNACE_COMPONENTS = "furnace:components";
    /** 서버가 직접 해석·재작성하는 최상위 키. 나머지는 extraNbt 로 보존된다. */
    private static final Set<String> KNOWN_KEYS = Set.of("DataVersion", "xPos", "zPos", "yPos", "Status", "LastUpdate",
            "sections", "Heightmaps", "block_entities", "entities", "isLightOn", "InhabitedTime", "PostProcessing", "structures",
            AnvilChunkCodec.LIGHT_VERSION_KEY, AnvilChunkCodec.STARLIGHT_VERSION_KEY);
    /**
     * Furnace 가 쓴 빛 표시(T-012): 이 판의 빛 엔진으로 계산해 쓴 빛이면 읽을 때 다시 계산하지 않고 그대로 쓴다. 표시가 없거나 다르면
     * (바닐라·옛 Furnace 가 쓴 청크, 빛 엔진이 바뀐 뒤) 지금처럼 다시 계산한다. **빛 엔진의 결과가 바뀌는 수정을 하면 올린다**(light-batch-scene 빛 줄 bless — docs/testing/identitykit.md).
     */
    public static final String LIGHT_VERSION_KEY = "furnace:light_version";
    public static final int LIGHT_VERSION = 1;
    /**
     * Paper 가 쓴 빛 표시. 되돌려 쓰지 않는다 — 섹션의 상태 표시({@code starlight.*_state}) 없이 이것만 남으면 Paper 가 우리가 쓴 층을
     * "없는 층"으로 읽는다(표시가 없으면 다시 계산한다).
     */
    static final String STARLIGHT_VERSION_KEY = "starlight.light_version";
    static final int STARLIGHT_VERSION = 9;
    static final String STARLIGHT_BLOCK_STATE = "starlight.blocklight_state", STARLIGHT_SKY_STATE = "starlight.skylight_state";

    private final BlockRegistry registry;
    private final ItemRegistry items; // null 이면 상자를 초기 Furnace 형식으로 쓴다(바닐라 문자열 id 를 모름)
    private final List<String> biomeNames; // null 이면 바이옴을 저장·복원하지 않고 defaultBiome 사용
    private final Map<String, Integer> biomeIds = new HashMap<>();
    private final int defaultBiome;
    private final int minY;
    private final int sectionCount;
    private volatile LongSupplier gameTime = () -> 0L;

    public AnvilChunkCodec(BlockRegistry registry, int biomeId) {
        this(registry, biomeId, null);
    }

    public AnvilChunkCodec(BlockRegistry registry, int biomeId, ItemRegistry items) {
        this(registry, items, null, biomeId, ChunkColumn.MIN_Y, ChunkColumn.SECTION_COUNT);
    }

    public AnvilChunkCodec(BlockRegistry registry, ItemRegistry items, List<String> biomeNames, int defaultBiome,
                           int minY, int sectionCount) {
        this.registry = registry;
        this.items = items;
        this.biomeNames = biomeNames;
        this.defaultBiome = defaultBiome;
        this.minY = minY;
        this.sectionCount = sectionCount;
        if (biomeNames != null) for (int i = 0; i < biomeNames.size(); i++) biomeIds.put(biomeNames.get(i), i);
    }

    /** LastUpdate 에 쓸 월드 게임 시간 공급자. */
    public void gameTime(LongSupplier s) { this.gameTime = s; }

    // ------------------------------------------------------------------ write

    public NbtCompound toNbt(ChunkColumn col, int chunkX, int chunkZ) {
        return toNbt(ChunkSnapshot.forSave(chunkX, chunkZ, col));
    }

    public NbtCompound toNbt(ChunkSnapshot snap) {
        ChunkSnapshot.SaveData save = snap.save();
        int colMinY = save != null ? save.minY() : minY;
        NbtCompound root = new NbtCompound();
        if (save != null && save.extraNbt() != null) root.tags().putAll(save.extraNbt().tags());   // 맨 위만 더한다 — 속은 고치지 않으므로 저장본과 나눠 쓴다
        root.putInt("DataVersion", DATA_VERSION);
        root.putInt("xPos", snap.chunkX());
        root.putInt("zPos", snap.chunkZ());
        root.putInt("yPos", colMinY >> 4);
        root.putString("Status", "minecraft:full");
        root.putLong("LastUpdate", gameTime.getAsLong());
        root.putLong("InhabitedTime", save != null ? save.inhabitedTime() : 0L);
        root.put("isLightOn", (byte) (snap.light() != null ? 1 : 0));
        if (snap.light() != null) root.putInt(LIGHT_VERSION_KEY, LIGHT_VERSION);

        ChunkSnapshot.Section[] secs = snap.sections();
        NbtList sections = new NbtList(NbtIo.TAG_COMPOUND);
        int minSection = colMinY >> 4;
        int lightBase = org.domi.furnace.server.light.ChunkLight.baseIndex(colMinY, colMinY + secs.length * 16);   // 맨 아래 빛 섹션(minSection - 1)의 자리
        boolean skyColumn = hasAnySky(snap.light(), lightBase, secs.length + 2);
        for (int i = 0; i < secs.length; i++) {
            NbtCompound s = new NbtCompound();
            s.putCompound("block_states", blockStates(secs[i]));
            s.putCompound("biomes", biomes(secs[i]));
            s.putByte("Y", (byte) (minSection + i));
            putLight(s, snap.light(), lightBase + i + 1, skyColumn);
            sections.add(s);
        }
        if (snap.light() != null) {   // 바닐라처럼 위·아래 빛 전용 섹션도 쓴다(비어 있으면 생략)
            for (int li : new int[]{0, secs.length + 1}) {
                NbtCompound s = new NbtCompound();
                s.putByte("Y", (byte) (minSection - 1 + li));
                putLight(s, snap.light(), lightBase + li, skyColumn);
                if (s.contains("SkyLight") || s.contains("BlockLight")) sections.add(s);
            }
        }
        root.putList("sections", sections);

        NbtCompound heightmaps = new NbtCompound();
        if (save != null) {
            heightmaps.putLongArray("OCEAN_FLOOR", save.oceanFloorHeightmap());
            heightmaps.putLongArray("MOTION_BLOCKING_NO_LEAVES", save.motionBlockingNoLeavesHeightmap());
        }
        heightmaps.putLongArray("MOTION_BLOCKING", snap.heightmap());
        heightmaps.putLongArray("WORLD_SURFACE", snap.worldSurfaceHeightmap());
        root.putCompound("Heightmaps", heightmaps);

        NbtList blockEntities = new NbtList(NbtIo.TAG_COMPOUND);
        for (ChunkSnapshot.BlockEntitySnapshot be : snap.blockEntities()) {
            int x = snap.chunkX() * 16 + be.localX();
            int z = snap.chunkZ() * 16 + be.localZ();
            String blockName = blockNameAt(snap, colMinY, be.localX(), be.y(), be.localZ());
            NbtCompound chest = chestNbt(x, be.y(), z, blockName, be.tag());
            markUnpacked(chest);
            blockEntities.add(chest);
        }
        if (save != null) {
            for (ChunkSnapshot.BlockEntitySnapshot be : save.generatedBlockEntities()) {
                NbtCompound e = be.tag().copy();
                if (!(e.tags().get("id") instanceof String)) continue; // 바닐라도 id 없는 블록 엔티티는 버린다
                e.putInt("x", snap.chunkX() * 16 + be.localX());
                e.putInt("y", be.y());
                e.putInt("z", snap.chunkZ() * 16 + be.localZ());
                markUnpacked(e);
                blockEntities.add(e);
            }
        }
        root.putList("block_entities", blockEntities);

        if (save != null && !save.entities().isEmpty()) {
            NbtList entities = new NbtList(NbtIo.TAG_COMPOUND);
            save.entities().forEach(entities::add);
            root.putList("entities", entities);
        }
        if (!root.contains("structures")) {
            NbtCompound structures = new NbtCompound();
            structures.putCompound("References", new NbtCompound());
            structures.putCompound("starts", new NbtCompound());
            root.putCompound("structures", structures);
        }
        if (!root.contains("block_ticks")) root.putList("block_ticks", new NbtList(NbtIo.TAG_END));
        if (!root.contains("fluid_ticks")) root.putList("fluid_ticks", new NbtList(NbtIo.TAG_END));
        if (!root.contains("PostProcessing")) {   // 남은 표시가 있으면 레벨이 extraNbt 에 실어 둔 것(ChunkLevel.saveChunkTicks)
            NbtList postProcessing = new NbtList(NbtIo.TAG_LIST);
            for (int i = 0; i < secs.length; i++) postProcessing.add(new NbtList(NbtIo.TAG_END));
            root.putList("PostProcessing", postProcessing);
        }
        return root;
    }

    /**
     * 바닐라 LevelChunk.getBlockEntityNbtForSaving: 살아 있는 블록 엔티티는 saveWithFullMetadata 뒤에 keepPacked=false 를 붙여 저장한다
     * (같은 메서드 첫머리의 getBlockEntity 가 대기 NBT 를 승격하므로 완성 청크에는 false 만 쓰인다. 승격에 실패한 대기 NBT 는 true 로 저장되지 않고 사라진다).
     * Furnace 가 아직 해석하지 않아 NBT 그대로 들고 있는 생성·보존 블록 엔티티도 바닐라에서는 살아 있는 쪽이라 같은 값을 쓴다 —
     * 디스크에서 true 로 읽어 온 것도 false 로 되쓴다. 항상 완성(full) 청크만 저장하므로 true 로 쓰는 길은 없다.
     */
    private static void markUnpacked(NbtCompound e) {
        e.tags().remove("keepPacked");   // Furnace 는 마지막에 넣는다(바닐라 파일 안 키 순서는 해시 맵 순서라 별개)
        e.putBoolean("keepPacked", false);
    }

    private String blockNameAt(ChunkSnapshot snap, int colMinY, int lx, int y, int lz) {
        int sec = (y - colMinY) >> 4;
        ChunkSnapshot.Section[] secs = snap.sections();
        if (sec < 0 || sec >= secs.length) return null;
        int state = secs[sec].blockAt(((y - colMinY) & 15) * 256 + lz * 16 + lx);
        return registry.nameOf(state);
    }

    /** 상자 블록 엔티티. 아이템 레지스트리가 있으면 바닐라 형식, 없으면 초기 Furnace 형식. */
    private NbtCompound chestNbt(int x, int y, int z, String blockName, NbtCompound furnaceTag) {
        NbtCompound e = new NbtCompound();
        NbtList src = furnaceTag != null && furnaceTag.contains("Items") ? furnaceTag.getList("Items") : new NbtList(NbtIo.TAG_COMPOUND);
        if (items == null) {
            e.putString("id", LEGACY_CHEST_ID);
            e.putList("Items", src);
        } else {
            e.putString("id", "minecraft:trapped_chest".equals(blockName) ? "minecraft:trapped_chest" : "minecraft:chest");
            NbtList out = new NbtList(NbtIo.TAG_COMPOUND);
            for (Object o : src.items()) {
                NbtCompound in = (NbtCompound) o;
                String name = items.nameOf(in.getInt("Id"));
                if (name == null || name.equals("minecraft:air")) continue;
                NbtCompound it = new NbtCompound();
                it.putByte("Slot", in.getByte("Slot"));
                it.putString("id", name);
                it.putInt("count", in.getInt("Count"));
                if (in.contains(org.domi.furnace.server.item.ItemNbt.KEY)) it.put(org.domi.furnace.server.item.ItemNbt.KEY, in.tags().get(org.domi.furnace.server.item.ItemNbt.KEY));
                out.add(it);
            }
            e.putList("Items", out);
        }
        if (furnaceTag != null && furnaceTag.tags().get("LootTable") instanceof String table) {
            e.putString("LootTable", table);
            if (furnaceTag.tags().get("LootTableSeed") instanceof Long seed) e.putLong("LootTableSeed", seed);
        }
        if (furnaceTag != null) {   // 이름·잠금·남은 컴포넌트·플러그인 영속 데이터(예전엔 스냅숏에만 있고 디스크에 안 적혔다)
            for (String k : new String[] {"CustomName", "lock", "components", org.domi.furnace.server.block.entity.BlockEntity.BUKKIT_VALUES}) {
                if (furnaceTag.contains(k)) e.put(k, furnaceTag.tags().get(k));
            }
        }
        e.putInt("x", x);
        e.putInt("y", y);
        e.putInt("z", z);
        return e;
    }

    /**
     * T-015: 섹션을 int[4096] 으로 펼치지 않고 묶인 팔레트에서 첫 등장 순 색인으로 바로 — {@link #blockStatesFromArray} 와 같은 NBT.
     * 펼친 배열만 있거나 직접 저장(서로 다른 값 257개 이상)이면 옛 경로.
     */
    private NbtCompound blockStates(ChunkSnapshot.Section sec) {
        FirstSeenIndex ix = sec.blockIndex();
        if (ix == null) return blockStatesFromArray(sec.blocks());
        int distinct = ix.size();
        NbtList paletteList = new NbtList(NbtIo.TAG_COMPOUND);
        for (int i = 0; i < distinct; i++) paletteList.add(paletteEntryOf(ix.value(i)));
        NbtCompound bs = new NbtCompound();
        bs.putList("palette", paletteList);
        // 원본 묶인 배열을 그대로 받을 수 있다 — 스냅샷 읽기 사본의 것이라 아무도 고치지 않는다.
        // 이 NBT 를 바깥(플러그인 등)에 넘겨 고칠 수 있게 하려면 data 를 clone 해서 넘긴다
        if (distinct > 1) bs.putLongArray("data", ix.pack(Math.max(4, ceillog2(distinct))));
        return bs;
    }

    /** {@link #blockStates} 의 바이옴판 — {@link #biomesFromArray} 와 같은 NBT. */
    private NbtCompound biomes(ChunkSnapshot.Section sec) {
        if (biomeNames == null) return biomesFromArray(null);
        FirstSeenIndex ix = sec.biomeIndex();
        if (ix == null) return biomesFromArray(sec.biomes());
        NbtCompound out = new NbtCompound();
        NbtList paletteList = new NbtList(NbtIo.TAG_STRING);
        int distinct = ix.size();
        for (int i = 0; i < distinct; i++) {
            int id = ix.value(i);
            paletteList.add(id >= 0 && id < biomeNames.size() ? biomeNames.get(id) : "minecraft:plains");
        }
        out.putList("palette", paletteList);
        if (distinct > 1) out.putLongArray("data", ix.pack(ceillog2(distinct)));
        return out;
    }

    /** PalettedContainer.pack 의 블록 상태 형식. */
    private NbtCompound blockStatesFromArray(int[] blocks) {
        FirstSeen fs = FIRST_SEEN.get();
        int distinct = fs.index(blocks);
        NbtList paletteList = new NbtList(NbtIo.TAG_COMPOUND);
        for (int i = 0; i < distinct; i++) paletteList.add(paletteEntryOf(fs.values[i]));
        NbtCompound bs = new NbtCompound();
        bs.putList("palette", paletteList);
        if (distinct > 1) bs.putLongArray("data", fs.pack(Math.max(4, ceillog2(distinct)), blocks.length));
        return bs;
    }

    /** PalettedContainer.pack 의 바이옴 형식(1~3비트 선형, 그 이상은 ceillog2). */
    private NbtCompound biomesFromArray(int[] biomes) {
        NbtCompound out = new NbtCompound();
        NbtList paletteList = new NbtList(NbtIo.TAG_STRING);
        if (biomeNames == null) {
            paletteList.add("minecraft:plains");
            out.putList("palette", paletteList);
            return out;
        }
        FirstSeen fs = FIRST_SEEN.get();
        int distinct = fs.index(biomes);
        for (int i = 0; i < distinct; i++) {
            int id = fs.values[i];
            paletteList.add(id >= 0 && id < biomeNames.size() ? biomeNames.get(id) : "minecraft:plains");
        }
        out.putList("palette", paletteList);
        if (distinct > 1) out.putLongArray("data", fs.pack(ceillog2(distinct), biomes.length));
        return out;
    }

    private static final ThreadLocal<FirstSeen> FIRST_SEEN = ThreadLocal.withInitial(FirstSeen::new);

    /**
     * 값 → 첫 등장 순 팔레트 인덱스(예전 HashMap<Integer,Integer> 와 같은 순서·결과). 칸마다 박싱·해시맵을 타던 것이
     * 저장 toNbt 비용의 대부분이었다. 스레드마다 작업 배열 하나를 다시 쓴다(세대 번호로 비우기 생략). 재진입하지 않는다.
     */
    static final class FirstSeen {
        private static final int CAP = 8192;   // 4096 칸이 모두 달라도 적재율 1/2
        private final int[] keys = new int[CAP], ids = new int[CAP], stamp = new int[CAP];
        final int[] values = new int[4096];
        private final int[] cellIds = new int[4096];
        private int gen;

        /** 칸 배열의 팔레트를 만들고 서로 다른 값 수를 돌려준다. values[0..n) 이 팔레트, cellIds 가 칸별 인덱스. */
        int index(int[] cells) {
            if (++gen == 0) { java.util.Arrays.fill(stamp, 0); gen = 1; }
            int g = gen, n = 0, mask = CAP - 1;
            for (int i = 0; i < cells.length; i++) {
                int v = cells[i];
                int h = v * 0x9E3779B9;
                int s = (h ^ (h >>> 16)) & mask;
                while (true) {
                    if (stamp[s] != g) {
                        stamp[s] = g;
                        keys[s] = v;
                        ids[s] = n;
                        values[n] = v;
                        cellIds[i] = n++;
                        break;
                    }
                    if (keys[s] == v) { cellIds[i] = ids[s]; break; }
                    s = (s + 1) & mask;
                }
            }
            return n;
        }

        /** 직전 index 의 칸별 인덱스를 bits 비트로 묶는다. */
        long[] pack(int bits, int size) {
            BitStorage store = new BitStorage(bits, size);
            for (int i = 0; i < size; i++) store.set(i, cellIds[i]);
            return store.data();
        }
    }

    private static int ceillog2(int n) { return 32 - Integer.numberOfLeadingZeros(n - 1); }

    // 팰릿 엔트리: canonical key(name 또는 name;k=v,...)를 Name + Properties(있으면)로 분해해 왕복 시 state 보존.
    private NbtCompound paletteEntryOf(int stateId) {
        NbtCompound entry = new NbtCompound();
        String key = registry.canonicalKeyOf(stateId);
        if (key == null) {
            entry.putString("Name", registry.nameOf(stateId));
            return entry;
        }
        int semi = key.indexOf(';');
        if (semi < 0) {
            entry.putString("Name", key);
            return entry;
        }
        entry.putString("Name", key.substring(0, semi));
        NbtCompound props = new NbtCompound();
        for (String kv : key.substring(semi + 1).split(",")) {
            int eq = kv.indexOf('=');
            if (eq < 0) continue;
            props.putString(kv.substring(0, eq), kv.substring(eq + 1));
        }
        entry.putCompound("Properties", props);
        return entry;
    }

    /**
     * 하늘빛은 하늘이 있는 열(어느 층이든 0 이 아닌 하늘빛)이면 모두 0 인 층도 쓴다. 바닐라는 빠진 하늘빛 층을 0 이 아니라 위쪽 층의 맨 아래 줄로
     * 채울 수 있다(SkyLightSectionStorage.createDataLayer → repeatFirstLayer, 섹션을 위에서 아래로 만들 때) — 반 블록 지붕 아래 밀폐된
     * 어두운 방처럼 맨 아래 줄이 밝은 층 밑의 0 층을 빼면 바닐라가 이 월드를 열 때 방 전체가 하늘빛 15 가 된다(바닐라 서버로 확인,
     * docs/feature-parity/context-notes/2026-11-13-skylight-zero-layers.md). 바닐라도 한 번 빛이 닿았다 0 이 된 층은 0 배열로 쓴다.
     * 블록빛은 빠진 층을 늘 0 으로 만들므로(BlockLightSectionStorage) 모두 0 이면 뺀다. 하늘 없는 차원은 하늘빛을 쓰지 않는다.
     */
    private static void putLight(NbtCompound s, ChunkSnapshot.Light l, int idx, boolean skyColumn) {
        if (l == null) return;
        if (skyColumn || nonZero(l.sky()[idx])) s.putByteArray("SkyLight", l.sky()[idx]);
        if (nonZero(l.block()[idx])) s.putByteArray("BlockLight", l.block()[idx]);
    }

    private static boolean hasAnySky(ChunkSnapshot.Light l, int from, int count) {
        if (l == null) return false;
        for (int i = from; i < from + count; i++) if (nonZero(l.sky()[i])) return true;
        return false;
    }

    private static boolean nonZero(byte[] a) {
        for (byte b : a) if (b != 0) return true;
        return false;
    }

    // ------------------------------------------------------------------ read

    /** 완성된 청크인가(Status 가 full 이거나 없음). */
    public static boolean isFull(NbtCompound root) {
        return !(root.tags().get("Status") instanceof String status) || status.equals("minecraft:full") || status.equals("full");
    }

    private static boolean anyMark(NbtList sections) {
        for (Object o : sections.items()) if (o instanceof NbtList l && !l.items().isEmpty()) return true;
        return false;
    }

    /** 완성되지 않은 청크(Status ≠ full)는 null — 호출 측이 새로 생성한다. */
    public ChunkColumn fromNbt(NbtCompound root) {
        if (!isFull(root)) {
            return null;
        }
        ChunkColumn col = new ChunkColumn(defaultBiome, registry.directBits(), ChunkColumn.DEFAULT_BIOME_DIRECT_BITS, minY, sectionCount);
        int minSection = minY >> 4;
        NbtList sections = root.contains("sections") ? root.getList("sections") : new NbtList(NbtIo.TAG_COMPOUND);
        boolean[] blocksLoaded = new boolean[sectionCount];   // 새 컬럼 섹션은 전부 AIR(0)
        for (Object o : sections.items()) {
            NbtCompound s = (NbtCompound) o;
            int sectionIdx = s.getByte("Y") - minSection;
            if (sectionIdx < 0 || sectionIdx >= sectionCount) continue; // 조명 전용 섹션(위·아래 한 칸)
            if (s.contains("block_states")) {
                applyBlockStates(col, sectionIdx, s.getCompound("block_states"), !blocksLoaded[sectionIdx]);
                blocksLoaded[sectionIdx] = true;
            }
            if (biomeNames != null && s.contains("biomes")) applyBiomes(col, sectionIdx, s.getCompound("biomes"));
        }
        readStoredLight(root, sections, col, minSection);
        col.rebuildHeightmapsAfterSurface();
        // 하이트맵 값은 최저 높이부터 센 것이라, 최저 높이가 바뀌었으면 위에서 다시 센 것을 쓴다
        if (!(root.tags().get("yPos") instanceof Integer yPos) || yPos == minSection) adoptStoredHeightmaps(root, col);
        if (root.contains("block_entities")) {
            for (Object o : root.getList("block_entities").items()) {
                // 블록 엔티티 하나가 이상해도 청크 전체 로드가 실패하면 안 된다(실패한 청크는 영구 로드 불가가 됐었다).
                try {
                    NbtCompound be = (NbtCompound) o;
                    if (root.containsNumber("xPos") && root.containsNumber("zPos")) moveIntoChunk(be, root.getInt("xPos"), root.getInt("zPos"));
                    String id = be.tags().get("id") instanceof String s ? s : null;
                    if (LEGACY_CHEST_ID.equals(id)) {
                        col.putChest(legacyChestFromNbt(be));
                    } else if (items != null && ("minecraft:chest".equals(id) || "minecraft:trapped_chest".equals(id))) {
                        int x = be.getInt("x"), y = be.getInt("y"), z = be.getInt("z");
                        // 다른 종류와 같이 isValid: 그 칸이 같은 상자 블록일 때만 읽고, 아니면 바닐라처럼 경고하고 버린다
                        if (id.equals(org.domi.furnace.server.block.Blocks.get().nameOfState(col.getBlock(x & 15, y, z & 15)))) {
                            col.putChest(vanillaChestFromNbt(be));
                        } else {
                            org.slf4j.LoggerFactory.getLogger(AnvilChunkCodec.class).warn(Lang.t("codec.be-mismatch", id, x, y, z));
                        }
                    } else if (id != null && org.domi.furnace.server.block.entity.BlockEntities.known(id)) {
                        int x = be.getInt("x"), y = be.getInt("y"), z = be.getInt("z");
                        var pos = new org.domi.furnace.server.block.Pos(x, y, z);
                        var typed = org.domi.furnace.server.block.entity.BlockEntities.loadStatic(pos, col.getBlock(x & 15, y, z & 15), be);
                        if (typed != null && typed.isValid(col.getBlock(x & 15, y, z & 15))) {
                            col.putBlockEntity(typed);
                        } else {
                            // 바닐라 promotePendingBlockEntity: 블록과 맞지 않으면 경고하고 버린다(다시 저장하지 않는다)
                            org.slf4j.LoggerFactory.getLogger(AnvilChunkCodec.class).warn(Lang.t("codec.be-mismatch", id, x, y, z));
                        }
                    } else if (id != null) {
                        // 아직 서버가 동작을 모르는 블록 엔티티(화로·표지판·스포너 등)는 NBT 그대로 보존해 다시 쓴다.
                        int x = be.getInt("x"), y = be.getInt("y"), z = be.getInt("z");
                        col.putGeneratedBlockEntity(x & 15, y, z & 15, be);
                    }
                } catch (RuntimeException e) {
                    org.slf4j.LoggerFactory.getLogger(AnvilChunkCodec.class).warn(Lang.t("codec.be-read-failed"), e);
                }
            }
        }
        if (root.contains("entities")) {
            for (Object o : root.getList("entities").items()) if (o instanceof NbtCompound e) col.addGeneratedEntity(e);
        }
        if (root.tags().get("InhabitedTime") instanceof Long t) col.inhabitedTime(t);
        NbtCompound extraStructures = null;
        if (root.tags().get("structures") instanceof NbtCompound st) {
            try {
                col.structures(org.domi.furnace.server.world.gen.structure.ChunkStructures.fromNbt(st));
            } catch (RuntimeException e) {
                // 해석에 실패해도 원본은 그대로 보존한다
                org.slf4j.LoggerFactory.getLogger(AnvilChunkCodec.class).warn(Lang.t("codec.structures-read-failed"), e);
                extraStructures = st;
            }
        }
        NbtCompound extra = new NbtCompound();
        for (var e : root.tags().entrySet()) if (!KNOWN_KEYS.contains(e.getKey())) extra.put(e.getKey(), e.getValue());
        // 바닐라·Paper 가 아직 돌리지 않은 후처리 표시 — 청크를 넣을 때 레벨이 가져간다(ChunkLevel.loadChunkTicks). 대부분은 빈 목록이라 들고 있지 않는다
        if (root.tags().get("PostProcessing") instanceof NbtList marks && anyMark(marks)) extra.put("PostProcessing", marks);
        if (extraStructures != null) extra.put("structures", extraStructures);
        org.domi.furnace.server.world.ChunkSnapshot.takeCustomBlocks(extra, col);   // 사용자 블록 표시는 컬럼이 따로 든다
        if (!extra.tags().isEmpty()) col.extraNbt(extra);
        return col;
    }

    /** 저장된 높이가 지금 차원과 같은가(데이터 팩이 월드 높이를 바꾸면 이미 있던 청크는 다르다 — 겹치는 구역만 읽고 나머지는 공기). */
    private boolean sameHeight(NbtCompound root, NbtList sections, int minSection) {
        if (root.tags().get("yPos") instanceof Integer yPos && yPos != minSection) return false;
        int blocks = 0;
        for (Object o : sections.items()) {
            NbtCompound s = (NbtCompound) o;
            if (!s.contains("block_states")) continue;
            int i = s.getByte("Y") - minSection;
            if (i < 0 || i >= sectionCount) return false;
            blocks++;
        }
        return blocks == sectionCount;
    }

    /** 바닐라 BlockEntity.getPosFromTag(1.21.5+): 없는 좌표는 0, 다른 청크를 가리키면 경고하고 이 청크의 같은 상대 위치로 옮긴다. */
    private static void moveIntoChunk(NbtCompound be, int chunkX, int chunkZ) {
        int x = be.containsNumber("x") ? be.getInt("x") : 0, y = be.containsNumber("y") ? be.getInt("y") : 0, z = be.containsNumber("z") ? be.getInt("z") : 0;
        if (x >> 4 != chunkX || z >> 4 != chunkZ) {
            org.slf4j.LoggerFactory.getLogger(AnvilChunkCodec.class).warn("Block entity {} found in a wrong chunk, expected position from chunk [{}, {}]",
                    be.tags().get("id"), chunkX, chunkZ);
            x = chunkX << 4 | x & 15;
            z = chunkZ << 4 | z & 15;
        }
        be.putInt("x", x);
        be.putInt("y", y);
        be.putInt("z", z);
    }

    /**
     * Furnace 가 이 판의 빛 엔진으로 쓴 빛이면 읽어 col 에 둔다(col.lightStored). 바닐라 ChunkSerializer.read 처럼 isLightOn 이면 섹션의
     * SkyLight·BlockLight 를 쓴다 — 없는 층은 0(우리 쓰기는 모두 0 인 블록빛 층과 하늘 없는 열의 하늘빛 층을 뺀다). 표시·판·높이가 하나라도 안 맞으면
     * Paper 가 쓴 빛인지 보고({@link #readStarlight}), 그것도 아니면 읽지 않는다(다시 계산).
     */
    private void readStoredLight(NbtCompound root, NbtList sections, ChunkColumn col, int minSection) {
        if (!(root.tags().get("isLightOn") instanceof Byte on)) return;
        boolean own = root.tags().get(LIGHT_VERSION_KEY) instanceof Integer v && v == LIGHT_VERSION && on == 1;
        if (!own && !(root.tags().get(STARLIGHT_VERSION_KEY) instanceof Integer sv && sv == STARLIGHT_VERSION)) return;
        if (!(root.tags().get("DataVersion") instanceof Integer dv) || dv != DATA_VERSION) return;
        if (!sameHeight(root, sections, minSection)) return;
        int minY = minSection * 16, maxY = minY + sectionCount * 16;
        int first = org.domi.furnace.server.light.ChunkLight.frameMinSection(minY, maxY), n = org.domi.furnace.server.light.ChunkLight.frameSections(minY, maxY);
        byte[][] sky = new byte[n][], block = new byte[n][];
        boolean[] skyKnown = own ? null : new boolean[n];
        boolean anyBlockState = false;
        for (Object o : sections.items()) {
            NbtCompound s = (NbtCompound) o;
            int y = s.getByte("Y");
            if (y < minSection - 1 || y > minSection + sectionCount) continue;   // 이 차원의 빛 섹션(위·아래 한 칸 포함)만
            int idx = y - first;
            if (idx < 0 || idx >= n) continue;
            if (s.tags().get("SkyLight") instanceof byte[] a) {
                if (a.length != org.domi.furnace.server.light.ChunkLight.LAYER_BYTES) return;
                sky[idx] = a;
            }
            if (s.tags().get("BlockLight") instanceof byte[] a) {
                if (a.length != org.domi.furnace.server.light.ChunkLight.LAYER_BYTES) return;
                block[idx] = a;
            }
            if (!own) {
                int skyState = starlightState(s, STARLIGHT_SKY_STATE, sky[idx]);
                int blockState = starlightState(s, STARLIGHT_BLOCK_STATE, block[idx]);
                if (skyState < 0 || blockState < 0) return;
                anyBlockState |= blockState != 0;
                skyKnown[idx] = skyState != 0;
            }
        }
        // 상태가 하나도 없으면 빛 없이 쓴 청크에 표시만 남은 것(옛 Furnace 가 되돌려 쓴 것)일 수 있다
        if (!own && !(anyBlockState && fillStarlightSky(sky, skyKnown, col, minSection, first))) return;
        col.light(org.domi.furnace.server.light.ChunkLight.fromLayers(minY, maxY, sky, block));
        col.light().foreign(!own);
        col.lightStored(true);
    }

    /**
     * Paper 가 섹션마다 쓰는 층 상태(SaveUtil·SWMRNibbleArray): 0(표시 없음) 층이 없음, 1 모두 0, 2 배열 있음. 배열과 상태가 어긋나거나 그 밖의
     * 값(3 = 숨긴 층)이면 -1 — 그 청크는 다시 계산한다.
     */
    private static int starlightState(NbtCompound s, String key, byte[] layer) {
        Object v = s.tags().get(key);
        int state = v == null ? 0 : v instanceof Integer i ? i : -1;
        return (state == 2) == (layer != null) && state >= 0 && state <= 2 ? state : -1;
    }

    /**
     * Paper 가 층을 안 쓴 하늘빛 섹션을 Paper 가 읽는 값으로 채운다(StarLightInterface.getSkyLightValue): 블록이 있는 가장 높은 섹션보다 위는 15,
     * 그 아래는 위쪽 첫 층의 맨 아래 줄을 내려 쓰고, 위에 층이 없으면 15. 블록이 있는 섹션 둘레에는 늘 층을 만들므로, 블록이 있는데 하늘빛 층이
     * 하나도 없으면 하늘 없는 차원이다(모두 0). 블록이 없는 청크는 하늘이 있는지 알 수 없어 거짓을 돌려준다(다시 계산).
     */
    private boolean fillStarlightSky(byte[][] sky, boolean[] known, ChunkColumn col, int minSection, int first) {
        int top = sectionCount - 1;
        while (top >= 0 && col.sectionOnlyAirExact(top)) top--;
        if (top < 0) return false;
        int from = minSection - 1 - first, to = minSection + sectionCount - first;   // 이 차원의 빛 섹션(위·아래 한 칸 포함)
        boolean any = false;
        for (int i = from; i <= to; i++) any |= known[i];
        if (!any) return true;
        byte[] above = null;   // 바로 위쪽의 저장된 층(모두 0 인 층은 ZERO)
        boolean seen = false;
        for (int i = to; i >= from; i--) {
            if (known[i]) {
                above = sky[i];
                seen = true;
            } else if (!seen || i + first > minSection + top) {
                sky[i] = org.domi.furnace.server.light.ChunkLight.fullLayer();
            } else if (above != null) {
                byte[] l = sky[i] = new byte[org.domi.furnace.server.light.ChunkLight.LAYER_BYTES];
                for (int y = 0; y < 16; y++) System.arraycopy(above, 0, l, y << 7, 128);   // y<<8 칸 = 128바이트 한 줄
            }
        }
        return true;
    }

    /** 바닐라 1.21 상자: Items[{Slot:byte, id:"minecraft:..", count:int, components?}]. components 는 바닐라 코덱으로 읽는다. */
    private ChestBlockEntity vanillaChestFromNbt(NbtCompound e) {
        int x = e.getInt("x");
        int y = e.getInt("y");
        int z = e.getInt("z");
        ItemStack[] stacks = new ItemStack[ChestBlockEntity.SLOTS];
        java.util.Arrays.fill(stacks, ItemStack.EMPTY);
        if (e.contains("Items")) {
            for (Object io : e.getList("Items").items()) {
                try {
                    NbtCompound ie = (NbtCompound) io;
                    int slot = ie.getByte("Slot") & 0xFF;
                    if (slot >= stacks.length) continue;
                    String name = ie.getString("id");
                    int itemId = items.idOf(name);
                    int count = ie.contains("count") ? ie.getInt("count") : 1;
                    if (itemId <= 0 || count <= 0) continue;
                    var patch = org.domi.furnace.server.item.ItemNbt.read(ie, name, FURNACE_COMPONENTS);
                    if (patch == null) continue;
                    stacks[slot] = new ItemStack(itemId, count, patch);
                } catch (RuntimeException ex) {
                    // 이상한 항목은 그 슬롯만 건너뛴다
                }
            }
        }
        ChestBlockEntity chest = new ChestBlockEntity("minecraft:trapped_chest".equals(e.tags().get("id")) ? "minecraft:trapped_chest" : "minecraft:chest", x, y, z, stacks);
        if (e.tags().get("LootTable") instanceof String table) {
            chest.lootTable = table;
            chest.lootableData().load(e);   // Paper tryLoadLootTable
            chest.lootSeed = e.tags().get("LootTableSeed") instanceof Long seed ? seed : 0L;
        }
        chest.customName = org.domi.furnace.server.item.FlatText.ofTag(e.tags().get("CustomName"));
        chest.lock = org.domi.furnace.server.item.LockCode.load(e);
        chest.readBukkitValues(e);
        chest.loadComponents(e);
        return chest;
    }

    private ChestBlockEntity legacyChestFromNbt(NbtCompound e) {
        int x = e.getInt("x");
        int y = e.getInt("y");
        int z = e.getInt("z");
        ItemStack[] stacks = new ItemStack[ChestBlockEntity.SLOTS];
        java.util.Arrays.fill(stacks, ItemStack.EMPTY);
        if (e.contains("Items")) {
            for (Object io : e.getList("Items").items()) {
                NbtCompound ie = (NbtCompound) io;
                int slot = ie.getByte("Slot") & 0xFF;
                if (slot >= stacks.length) continue;
                int itemId = ie.getInt("Id");
                var patch = org.domi.furnace.server.item.ItemNbt.read(ie, items != null ? items.nameOf(itemId) : null, "Comp");
                if (patch == null) continue;
                stacks[slot] = new ItemStack(itemId, ie.getInt("Count"), patch);
            }
        }
        ChestBlockEntity chest = new ChestBlockEntity(x, y, z, stacks);
        chest.readBukkitValues(e);
        chest.loadComponents(e);
        return chest;
    }

    /** 바이옴 이름 → 번호. 표에 없으면 살아 있는 목록에서 찾는다(시작 뒤 늦게 붙은 바이옴 — RegistrySet 늦은 꼬리). */
    private int biomeId(String name) {
        Integer id = biomeIds.get(name);
        if (id != null) return id;
        int i = biomeNames.size() > biomeIds.size() ? biomeNames.indexOf(name) : -1;
        return i >= 0 ? i : defaultBiome;
    }

    private void applyBiomes(ChunkColumn col, int sectionIdx, NbtCompound bs) {
        NbtList paletteList = bs.getList("palette");
        int[] ids = new int[paletteList.size()];
        for (int i = 0; i < ids.length; i++) ids[i] = biomeId((String) paletteList.get(i));
        if (ids.length == 0) return;
        ChunkSection section = col.sections()[sectionIdx];
        if (!bs.contains("data")) {
            section.fillBiome(ids[0]);
            return;
        }
        BitStorage store = BitStorage.wrap(ceillog2(ids.length), 64, bs.getLongArray("data"));
        section.replaceBiomesIndexed(ids, store);
    }

    private void applyBlockStates(ChunkColumn col, int sectionIdx, NbtCompound bs, boolean bulk) {
        NbtList paletteList = bs.getList("palette");
        int[] paletteIds = new int[paletteList.size()];
        for (int i = 0; i < paletteIds.length; i++) {
            NbtCompound entry = (NbtCompound) paletteList.get(i);
            String name = entry.getString("Name");
            if (entry.contains("Properties")) {
                Map<String, String> props = new HashMap<>();
                for (var e : entry.getCompound("Properties").tags().entrySet()) {
                    props.put(e.getKey(), (String) e.getValue());
                }
                paletteIds[i] = registry.stateIdOrAir(name, props);
            } else {
                paletteIds[i] = registry.stateIdOrAir(name);
            }
        }
        int baseY = minY + sectionIdx * 16;
        // N-09: 이 섹션을 처음 채우면(보통 경우) 4096 칸을 배열로 풀어 한 번에 넣는다. 같은 Y 섹션이 두 번 나오는
        // 비정상 NBT 등 이미 채운 섹션이면 예전 블록별 경로(공기는 건너뜀 = 덮어쓰지 않음)를 그대로 탄다.
        if (!bs.contains("data")) {
            if (paletteIds.length == 0 || paletteIds[0] == ChunkSection.AIR) return; // 전부 air
            if (bulk) {
                int[] blocks = new int[4096];
                java.util.Arrays.fill(blocks, paletteIds[0]);
                col.loadSectionBlocks(sectionIdx, blocks);
                return;
            }
            for (int idx = 0; idx < 4096; idx++) setFromIndex(col, baseY, idx, paletteIds[0]);
            return;
        }
        long[] data = bs.getLongArray("data");
        int bits = Math.max(4, ceillog2(paletteIds.length));
        BitStorage store = BitStorage.wrap(bits, 4096, data);
        if (bulk) {
            col.loadSectionIndexed(sectionIdx, paletteIds, store);   // 펼치지 않고 팔레트 인덱스 그대로(같은 결과)
            return;
        }
        for (int idx = 0; idx < 4096; idx++) {
            int stateId = paletteIds[store.get(idx)];
            if (stateId != ChunkSection.AIR) setFromIndex(col, baseY, idx, stateId);
        }
    }

    /**
     * 바닐라 ChunkSerializer 처럼 저장된 하이트맵(긴 정수 배열 태그)을 쓴다 — 낡았어도 그대로(고정 하이트맵, N2b 설계 3.5·R7). 없는 종류는 지금 블록에서,
     * 길이가 틀린 종류는 바닐라 Heightmap.setRawData 처럼 경고 뒤 지금 블록에서. 저장값이 지금 블록과 같으면(보통 — Furnace 가 저장한 청크) 할 일이 없다.
     */
    private static void adoptStoredHeightmaps(NbtCompound root, ChunkColumn col) {
        if (!(root.tags().get("Heightmaps") instanceof NbtCompound hm)) return;
        HeightmapType[] types = HeightmapType.values();
        long[][] stored = new long[types.length][];
        boolean any = false;
        for (int k = 0; k < types.length; k++) {
            if (hm.tags().get(types[k].name()) instanceof long[] raw) {
                stored[k] = raw;
                any = true;
            }
        }
        if (!any) return;
        for (HeightmapType bad : col.adoptStoredHeightmaps(stored)) {
            org.slf4j.LoggerFactory.getLogger(AnvilChunkCodec.class).warn(Lang.t("codec.heightmap-length", root.getInt("xPos"), root.getInt("zPos"), bad.name(), col.heightmapRawLength(), stored[bad.ordinal()].length));
        }
    }

    // 섹션 로컬 index(y*256+z*16+x) → ChunkColumn.setBlock(x, worldY, z)
    private void setFromIndex(ChunkColumn col, int baseY, int idx, int stateId) {
        col.setBlock(idx & 15, baseY + (idx >> 8), (idx >> 4) & 15, stateId);
    }
}

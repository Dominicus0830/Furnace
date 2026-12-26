// 데이터 팩으로 넣은 구조물이 새 청크에 생기는가: 구조물·세트·조각 풀·처리 목록·태그(정의)와 모양(.nbt)을 팩에서 읽는다.
// 바닐라 데이터가 없는 곳에서도 돌도록 "가짜 바닐라" 루트를 쓴다 — 바닐라 몫은 서버 내장 자료가 채운다.
package org.domi.furnace.server.world.gen;

import static org.junit.jupiter.api.Assertions.*;

import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.ItemContextExtension;
import org.domi.furnace.server.data.DataPackManager;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.ChunkColumn;
import org.domi.furnace.server.world.ItemRegistry;
import org.domi.furnace.server.world.anvil.AnvilChunkCodec;
import org.domi.furnace.server.world.anvil.RegionFileStore;
import org.domi.furnace.server.world.gen.structure.StructureLocator;
import org.domi.furnace.server.world.gen.structure.StructureRegistry;
import org.domi.furnace.server.world.gen.structure.template.BlockStateTable;
import org.domi.furnace.server.world.gen.structure.template.StructureTemplate;
import org.domi.furnace.server.world.gen.structure.template.TemplateManager;
import org.domi.furnace.server.world.storage.LevelData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

@ExtendWith(ItemContextExtension.class)
class DatapackStructuresTest {
    private static final BlockRegistry REG = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
    private static final RegistrySet REGS = RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt");
    private static final String GOLD = "minecraft:gold_block", REDSTONE = "minecraft:redstone_block", DIAMOND = "minecraft:diamond_block";
    private static final int BASE_X = 20, BASE_Z = 3;   // 바닥 조각은 16칸보다 길어 어디에 놓여도 청크 경계를 넘는다
    private static final List<String> TOWERS = List.of("mypack:tower");

    @TempDir Path tmp;
    private DataPackManager packs;

    @AfterEach
    void tearDown() {
        if (packs != null) packs.close();
        assertSame(WorldgenPacks.BUILTIN, WorldgenPacks.current(), "닫으면 내장 자료로 돌아간다");
    }

    // ------------------------------------------------------------------ 팩 만들기

    private static void write(Path p, String s) throws Exception {
        Files.createDirectories(p.getParent());
        Files.writeString(p, s);
    }

    private Path pack(String name) throws Exception {
        Path dir = tmp.resolve("datapacks/" + name);
        write(dir.resolve("pack.mcmeta"), "{\"pack\":{\"description\":\"t\",\"pack_format\":15}}");
        return dir;
    }

    private static NbtCompound jigsaw(String name, String target, String pool, String finalState) {
        NbtCompound t = new NbtCompound();
        t.putString("id", "minecraft:jigsaw");
        t.putString("name", name);
        t.putString("target", target);
        t.putString("pool", pool);
        t.putString("final_state", finalState);
        t.putString("joint", "rollable");
        return t;
    }

    private static int state(String name) { return REG.defaultStateId(name); }

    private static int jigsawState(String orientation) {
        BlockStateTable t = BlockStateTable.of(REG);
        return t.with(state("minecraft:jigsaw"), "orientation", orientation);
    }

    private static void template(Path pack, String ns, String path, StructureTemplate t) throws Exception {
        Path f = pack.resolve("data/" + ns + "/structures/" + path + ".nbt");
        Files.createDirectories(f.getParent());
        try (OutputStream out = Files.newOutputStream(f)) { NbtIo.writeGzip(out, t.toNbt(BlockStateTable.of(REG)), ""); }
    }

    /** 20x2x3 바닥: 아래층은 block, 위층은 석탄 블록(처리 목록이 레드스톤 블록으로 바꾼다)이고 가운데에 위를 보는 직소. */
    private static StructureTemplate base(String block) {
        List<StructureTemplate.BlockInfo> blocks = new ArrayList<>();
        for (int y = 0; y < 2; y++) for (int z = 0; z < BASE_Z; z++) for (int x = 0; x < BASE_X; x++) {
            if (y == 1 && x == 10 && z == 1) continue;
            blocks.add(new StructureTemplate.BlockInfo(x, y, z, state(y == 0 ? block : "minecraft:coal_block"), null));
        }
        blocks.add(new StructureTemplate.BlockInfo(10, 1, 1, jigsawState("up_north"),
                jigsaw("minecraft:empty", "mypack:plug", "mypack:tower/top", GOLD)));
        return StructureTemplate.ofWorld(BASE_X, 2, BASE_Z, blocks, List.of());
    }

    private static StructureTemplate top() {
        List<StructureTemplate.BlockInfo> blocks = new ArrayList<>();
        for (int y = 0; y < 3; y++) if (y > 0) blocks.add(new StructureTemplate.BlockInfo(0, y, 0, state(DIAMOND), null));
        blocks.add(new StructureTemplate.BlockInfo(0, 0, 0, jigsawState("down_north"), jigsaw("mypack:plug", "minecraft:empty", "minecraft:empty", DIAMOND)));
        return StructureTemplate.ofWorld(1, 3, 1, blocks, List.of());
    }

    private static String structure(String startPool, String biomes) {
        return "{\"type\":\"jigsaw\",\"biomes\":" + biomes + ",\"step\":\"surface_structures\",\"spawn_overrides\":{},\"start_pool\":\"" + startPool
                + "\",\"size\":3,\"start_height\":{\"absolute\":0},\"project_start_to_heightmap\":\"WORLD_SURFACE_WG\",\"use_expansion_hack\":false}";
    }

    private static String set(String structure, int salt) {
        return "{\"structures\":[{\"structure\":\"" + structure + "\",\"weight\":1}],\"placement\":{\"type\":\"minecraft:random_spread\",\"spacing\":8,\"separation\":4,\"salt\":" + salt + "}}";
    }

    /** 다른 이름공간(mypack)의 탑: 바닥(처리 목록 적용) 위에 직소로 꼭대기 조각이 붙는다. */
    private Path towerPack() throws Exception {
        Path p = pack("towers");
        Path wg = p.resolve("data/mypack/worldgen");
        write(wg.resolve("structure/tower.json"), structure("mypack:tower/start", "\"#mypack:has_tower\""));
        write(wg.resolve("structure_set/towers.json"), set("mypack:tower", 4242));
        write(wg.resolve("template_pool/tower/start.json"), "{\"fallback\":\"empty\",\"elements\":[{\"weight\":1,\"element\":{\"element_type\":\"single_pool_element\","
                + "\"location\":\"mypack:tower_base\",\"projection\":\"rigid\",\"processors\":\"mypack:swap\"}}]}");
        write(wg.resolve("template_pool/tower/top.json"), "{\"fallback\":\"minecraft:empty\",\"elements\":[{\"weight\":2,\"element\":{\"element_type\":\"minecraft:legacy_single_pool_element\","
                + "\"location\":\"mypack:tower_top\",\"projection\":\"rigid\",\"processors\":{\"processors\":[]}}}]}");
        write(wg.resolve("processor_list/swap.json"), "{\"processors\":[{\"processor_type\":\"rule\",\"rules\":[{\"input_predicate\":{\"predicate_type\":\"block_match\","
                + "\"block\":\"coal_block\"},\"location_predicate\":{\"predicate_type\":\"always_true\"},\"output_state\":{\"Name\":\"redstone_block\"}}]}]}");
        write(p.resolve("data/mypack/tags/worldgen/biome/has_tower.json"), "{\"values\":[\"minecraft:plains\",{\"id\":\"other:missing\",\"required\":false}]}");
        write(p.resolve("data/mypack/tags/worldgen/structure/mine.json"), "{\"values\":[\"mypack:tower\",\"#minecraft:village\"]}");
        template(p, "mypack", "tower_base", base(GOLD));
        template(p, "mypack", "tower_top", top());
        return p;
    }

    private void start() throws Exception {
        Files.createDirectories(tmp.resolve("vanilla/data/minecraft"));
        packs = DataPackManager.start(tmp.resolve("vanilla"), tmp, LevelData.create("world", 1L, true, false, org.domi.furnace.server.world.GameMode.SURVIVAL,
                false, org.domi.furnace.server.world.Difficulty.EASY, List.of("vanilla"), List.of()), REGS, true, List.of("vanilla"), List.of());
    }

    private static NoiseWorldSource flat(List<String> sets) {
        return NoiseWorldSource.flat(1234L, REG, REGS, new NoiseWorldSource.FlatSpec(SuperflatWorldSource.DEFAULT_LAYERS, "minecraft:plains", false, false, sets));
    }

    private static int count(NoiseWorldSource gen, StructureLocator.Found at, String block) {
        int n = 0, want = state(block), cx = at.x() >> 4, cz = at.z() >> 4;
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            ChunkColumn col = gen.generateWithFeatures(cx + dx, cz + dz);
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = -64; y < 200; y++) if (col.getBlock(x, y, z) == want) n++;
        }
        return n;
    }

    private static StructureLocator.Found find(NoiseWorldSource gen, List<String> ids) { return gen.structureLocator().findNearest(ids, 0, -60, 0, 20); }

    // ------------------------------------------------------------------ 시험

    /** 평지 새 땅: 바닥·직소로 붙은 꼭대기·처리 목록 결과가 청크 경계에서 잘리지 않고 전부 있다. */
    @Test
    void packStructureGeneratesInNewChunks() throws Exception {
        towerPack();
        start();
        NoiseWorldSource gen = flat(List.of("mypack:towers"));
        var f = find(gen, TOWERS);
        assertNotNull(f, "/locate 가 팩 구조물을 찾는다");
        assertEquals("mypack:tower", f.structureId());
        assertEquals(BASE_X * BASE_Z + 1, count(gen, f, GOLD), "아래층 전부 + 직소가 바뀐 칸");
        assertEquals(BASE_X * BASE_Z - 1, count(gen, f, REDSTONE), "처리 목록이 바꾼 위층");
        assertEquals(3, count(gen, f, DIAMOND), "직소로 이어 붙은 조각");
        assertEquals(0, count(gen, f, "minecraft:jigsaw"));
        // 명령·전리품 조건·API 가 묻는 목록에도 있다
        assertTrue(StructureRegistry.structureJsons().containsKey("mypack:tower"));
        assertTrue(StructureRegistry.isKnownSet("mypack:towers"));
        assertTrue(StructureRegistry.structureTag("mypack:mine").containsAll(List.of("mypack:tower", "minecraft:village_plains")));
        assertTrue(StructureRegistry.structureTagNames().containsAll(List.of("mypack:mine", "minecraft:village")));
        assertEquals("minecraft:jigsaw", WorldgenIndex.entries("minecraft:worldgen/structure").get("mypack:tower"));
    }

    /** 팩 구조물에 든 사용자 블록: 데이터·담긴 아이템이 청크 경계 양쪽에 모두 남고, 월드에 붙은 뒤 copied 를 부르라는 표시가 붙는다. */
    @Test
    void customBlocksInPackStructuresKeepTheirData() throws Exception {
        Path p = towerPack();
        var bottom = base(GOLD);
        List<StructureTemplate.CustomBlock> marks = new ArrayList<>();
        for (int x = 0; x < BASE_X; x++) marks.add(new StructureTemplate.CustomBlock(x, 0, 2, machine(x)));
        marks.add(new StructureTemplate.CustomBlock(3, 1, 0, machine(100)));   // 처리 목록이 바꾸는 석탄 칸 — 옮기지 않는다
        template(p, "mypack", "tower_base", StructureTemplate.ofWorld(BASE_X, 2, BASE_Z, bottom.palettes().get(0), List.of(), marks));
        var peak = top();
        template(p, "mypack", "tower_top", StructureTemplate.ofWorld(1, 3, 1, peak.palettes().get(0), List.of(), List.of(new StructureTemplate.CustomBlock(0, 2, 0, machine(50)))));
        start();
        NoiseWorldSource flat = flat(List.of("mypack:towers")), noise = NoiseWorldSource.overworld(1234L, REG, REGS);
        for (var at : List.of(java.util.Map.entry(flat, find(flat, TOWERS)), java.util.Map.entry(noise, noise.structureLocator().findNearest(TOWERS, 0, 70, 0, 100)))) {
            var seen = new java.util.TreeSet<Integer>();
            int cx = at.getValue().x() >> 4, cz = at.getValue().z() >> 4, chunks = 0, rows = 0;
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                ChunkColumn col = at.getKey().generateWithFeatures(cx + dx, cz + dz);
                var saved = col.customBlocksNbt(cx + dx, cz + dz);
                if (saved == null) continue;
                chunks++;
                for (Object o : saved.items()) {
                    NbtCompound row = (NbtCompound) o;
                    int[] pos = (int[]) row.tags().get("pos");
                    int n = ((NbtCompound) row.tags().get("data")).getInt("n");
                    assertEquals("test:machine", row.getString("id"));
                    assertEquals(n, ((NbtCompound) row.tags().get("block_entity")).getInt("n"));
                    assertTrue(row.contains("generated"), "copied 는 아직 부르지 않았다");
                    assertEquals(state(n == 50 ? DIAMOND : GOLD), col.getBlock(pos[0] & 15, pos[1], pos[2] & 15));
                    seen.add(n);
                    rows++;
                }
            }
            var want = new java.util.TreeSet<>(java.util.stream.IntStream.range(0, BASE_X).boxed().toList());
            want.add(50);
            assertEquals(want, seen);
            assertEquals(want.size(), rows, "한 칸에 하나씩");
            assertTrue(chunks >= 2, "청크 경계를 넘는다");
        }
    }

    /** 사용자 블록 저장 줄(CustomBlockEntry.write 꼴): 데이터와 블록 엔티티에 같은 번호. */
    private static NbtCompound machine(int n) {
        NbtCompound data = new NbtCompound(), be = new NbtCompound(), row = new NbtCompound();
        data.putInt("n", n);
        be.putInt("n", n);
        row.putString("id", "test:machine");
        row.putCompound("data", data);
        row.putCompound("block_entity", be);
        return row;
    }

    /** 노이즈 오버월드에서도 태그로 고른 바이옴(평원)에 생긴다. 지형은 팩이 없을 때와 같은 자리에서 찾은 바닐라 마을도 그대로 있다. */
    @Test
    void packStructureGeneratesInNoiseTerrain() throws Exception {
        List<String> village = StructureRegistry.structureTag("minecraft:village");
        var before = NoiseWorldSource.overworld(1234L, REG, REGS).structureLocator().findNearest(village, 0, 70, 0, 50);
        towerPack();
        start();
        NoiseWorldSource gen = NoiseWorldSource.overworld(1234L, REG, REGS);
        var f = gen.structureLocator().findNearest(TOWERS, 0, 70, 0, 100);
        assertNotNull(f);
        assertEquals(3, count(gen, f, DIAMOND));
        assertEquals(before, gen.structureLocator().findNearest(village, 0, 70, 0, 50), "바닐라 구조물 자리는 바뀌지 않는다");
    }

    /** 번호 순서 = 파일 이름(확장자 포함) 먼저, 그다음 이름공간 — 장식 난수 번호가 된다. */
    @Test
    void registryOrderFollowsVanillaFileOrder() throws Exception {
        Path p = towerPack();
        for (String id : List.of("mineshaft-b", "mineshaft", "zzz")) {
            write(p.resolve("data/aaa/worldgen/structure/" + id + ".json"), structure("mypack:tower/start", "\"minecraft:plains\""));
        }
        start();
        List<String> ids = new ArrayList<>(new StructureRegistry().ids());
        int i = ids.indexOf("aaa:mineshaft-b");
        assertEquals(List.of("aaa:mineshaft-b", "aaa:mineshaft", "minecraft:mineshaft", "minecraft:mineshaft_mesa"), ids.subList(i, i + 4));
        assertEquals("aaa:zzz", ids.get(ids.size() - 1));
    }

    /** 바닐라 정의를 팩이 덮는다(빈 세트 = 마을 끄기, 풀 바꾸기). filter 로 숨긴 세트는 사라진다. */
    @Test
    void packOverridesAndHidesVanillaDefinitions() throws Exception {
        Path p = towerPack();
        write(p.resolve("pack.mcmeta"), "{\"pack\":{\"description\":\"t\",\"pack_format\":15},\"filter\":{\"block\":[{\"namespace\":\"minecraft\",\"path\":\"worldgen/structure_set/strongholds\\\\.json\"}]}}");
        write(p.resolve("data/minecraft/worldgen/structure_set/villages.json"), "{\"structures\":[],\"placement\":{\"type\":\"minecraft:random_spread\",\"spacing\":34,\"separation\":8,\"salt\":10387312}}");
        write(p.resolve("data/minecraft/worldgen/structure/igloo.json"), structure("mypack:tower/start", "\"minecraft:plains\""));
        write(p.resolve("data/minecraft/worldgen/structure_set/igloos.json"), set("igloo", 99));
        start();
        NoiseWorldSource gen = flat(null);
        assertNull(gen.structureLocator().findNearest(StructureRegistry.structureTag("minecraft:village"), 0, -60, 0, 50));
        assertNull(gen.structureLocator().findNearest(List.of("minecraft:stronghold"), 0, -60, 0, 50));
        assertFalse(StructureRegistry.isKnownSet("minecraft:strongholds"));
        assertNotNull(gen.structureLocator().findNearest(List.of("minecraft:pillager_outpost"), 0, -60, 0, 100), "마을을 배제 구역으로 보는 전초기지는 그대로");
        NoiseWorldSource igloos = flat(List.of("minecraft:igloos"));
        assertEquals(3, count(igloos, find(igloos, List.of("minecraft:igloo")), DIAMOND));
    }

    /** /reload: 모양과 태그는 바뀌고 정의는 서버를 다시 켤 때까지 그대로다. */
    @Test
    void reloadChangesTemplatesAndTagsButNotDefinitions() throws Exception {
        Path p = towerPack();
        start();
        NoiseWorldSource gen = flat(List.of("mypack:towers"));
        var f = find(gen, TOWERS);
        assertTrue(count(gen, f, GOLD) > 0);
        template(p, "mypack", "tower_base", base("minecraft:iron_block"));
        write(p.resolve("data/mypack/worldgen/structure_set/towers.json"), "{\"structures\":[],\"placement\":{\"type\":\"minecraft:random_spread\",\"spacing\":8,\"separation\":4,\"salt\":1}}");
        packs.reload(List.of("vanilla", "file/towers"), Runnable::run).get(30, TimeUnit.SECONDS);
        assertEquals(1, count(gen, f, GOLD), "직소가 바뀐 칸만 금 블록");
        assertEquals(BASE_X * BASE_Z, count(gen, f, "minecraft:iron_block"));
        write(p.resolve("data/mypack/tags/worldgen/biome/has_tower.json"), "{\"values\":[\"minecraft:desert\"]}");
        packs.reload(List.of("vanilla", "file/towers"), Runnable::run).get(30, TimeUnit.SECONDS);
        assertEquals(Set.of("minecraft:desert"), Set.copyOf(gen.structureEngine().registry().structure("mypack:tower").biomes()));
    }

    /** 잘못된 항목은 그것만 빠지고 나머지 구조물은 그대로 생긴다 — 생성 중에 예외가 나지 않는다. */
    @Test
    void brokenEntriesAreSkipped() throws Exception {
        Path p = towerPack();
        Path wg = p.resolve("data/mypack/worldgen");
        write(wg.resolve("structure/not_json.json"), "{oops");
        write(wg.resolve("structure/unknown_type.json"), structure("mypack:tower/start", "\"minecraft:plains\"").replace("\"jigsaw\"", "\"mypack:mystery\""));
        write(wg.resolve("structure/too_deep.json"), structure("mypack:tower/start", "\"minecraft:plains\"").replace("\"size\":3", "\"size\":99"));
        write(wg.resolve("structure/bad_pool.json"), structure("mypack:bad", "\"minecraft:plains\""));
        write(wg.resolve("template_pool/bad.json"), "{\"fallback\":\"minecraft:empty\",\"elements\":[{\"weight\":1,\"element\":{\"element_type\":\"minecraft:single_pool_element\","
                + "\"location\":\"mypack:tower_top\",\"projection\":\"rigid\",\"processors\":\"mypack:nope\"}}]}");
        write(wg.resolve("structure_set/broken.json"), set("mypack:unknown_type", 5).replace("}],", "},{\"structure\":\"mypack:bad_pool\",\"weight\":1}],")
                .replace("\"salt\":5", "\"salt\":5,\"exclusion_zone\":{\"other_set\":\"mypack:nowhere\",\"chunk_count\":4}"));
        write(wg.resolve("structure_set/spacing.json"), set("mypack:tower", 5).replace("\"separation\":4", "\"separation\":8"));
        start();
        NoiseWorldSource gen = flat(List.of("mypack:towers", "mypack:broken", "mypack:spacing"));
        var ids = gen.structureEngine().registry().ids();
        assertTrue(ids.contains("mypack:tower") && ids.contains("mypack:bad_pool"));
        for (String bad : List.of("mypack:not_json", "mypack:unknown_type", "mypack:too_deep")) assertFalse(ids.contains(bad), bad);
        assertFalse(gen.structureEngine().registry().sets().containsKey("mypack:spacing"));
        assertNull(find(gen, List.of("mypack:bad_pool")), "풀을 읽지 못한 구조물은 생기지 않는다");
        assertEquals(3, count(gen, find(gen, TOWERS), DIAMOND));
    }

    /** 쓰던 월드에 팩을 넣으면 옛 땅에서 시작하는 새 구조물은 생기지 않는다(새 땅 쪽만 잘린 구조물이 없다). 새 땅에는 생긴다. */
    @Test
    void savedChunksKeepTheirOldStructureStarts() throws Exception {
        towerPack();
        start();
        var f = find(flat(List.of("mypack:towers")), TOWERS);
        packs.close();
        // 팩이 없던 때: 시작 청크만 만들어 저장한다
        List<String> biomes = REGS.entries("minecraft:worldgen/biome");
        AnvilChunkCodec codec = new AnvilChunkCodec(REG, ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"), biomes,
                biomes.indexOf("minecraft:plains"), ChunkColumn.MIN_Y, ChunkColumn.SECTION_COUNT);
        Path world = tmp.resolve("saved");
        RegionFileStore store = new RegionFileStore(world);
        int cx = f.x() >> 4, cz = f.z() >> 4;
        store.writeChunk(cx, cz, NbtIo.toBytes(codec.toNbt(flat(List.of()).generateWithFeatures(cx, cz), cx, cz), ""));
        // 팩을 넣고 다시 켠다
        start();
        NoiseWorldSource gen = flat(List.of("mypack:towers"));
        AnvilWorldSource src = new AnvilWorldSource(world, store, codec, gen);
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            ChunkColumn col = src.generate(cx + dx, cz + dz);
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = -60; y < -50; y++) assertNotEquals(state(GOLD), col.getBlock(x, y, z));
        }
        var next = find(gen, TOWERS);
        assertNotNull(next);
        assertFalse(next.x() >> 4 == cx && next.z() >> 4 == cz, "/locate 도 옛 청크를 가리키지 않는다");
        assertEquals(3, count(gen, next, DIAMOND), "새 땅에는 생긴다");
        store.closeAll();
    }

    /** 월드의 generated/ 에 저장한 모양이 팩 것보다 먼저다(바닐라 StructureTemplateManager 의 찾는 순서). 저장소가 바뀌면 다음 생성에 쓰인다. */
    @Test
    void worldTemplateManagerFeedsTheGenerator() throws Exception {
        towerPack();
        start();
        NoiseWorldSource gen = flat(List.of("mypack:towers"));
        TemplateManager m = TemplateManager.forWorld(tmp, REG);
        gen.structureEngine().templateManager(m);
        var f = find(gen, TOWERS);
        assertEquals(BASE_X * BASE_Z + 1, count(gen, f, GOLD));
        ResourceId id = ResourceId.parse("mypack:tower_base");
        m.put(id, base("minecraft:iron_block"));
        assertEquals(BASE_X * BASE_Z, count(gen, f, "minecraft:iron_block"));
        assertTrue(m.save(id));
        m.remove(id);
        assertEquals(BASE_X * BASE_Z, count(gen, f, "minecraft:iron_block"), "generated/ 파일이 팩보다 먼저");
    }

    /** 팩이 없으면: 정의 순서는 이름순 그대로이고, 월드 저장소로 읽은 내장 모양이 전에 바로 읽던 것과 모두 같다. */
    @Test
    void withoutPacksNothingChanges() throws Exception {
        start();
        assertFalse(WorldgenPacks.current().active());
        List<String> ids = new ArrayList<>(new StructureRegistry().ids());
        assertEquals(34, ids.size());
        assertEquals(new ArrayList<>(new java.util.TreeSet<>(ids)), ids);
        List<String> sets = new ArrayList<>(new StructureRegistry().sets().keySet());
        assertEquals(20, sets.size());
        assertEquals(new ArrayList<>(new java.util.TreeSet<>(sets)), sets);
        BlockStateTable table = BlockStateTable.of(REG);
        TemplateManager m = new TemplateManager(tmp.resolve("generated"), REG);
        Path root = Path.of(getClass().getClassLoader().getResource("worldgen/" + GameVersion.RESOURCE_TAG + "/structure").toURI());
        int n = 0;
        try (var files = Files.walk(root)) {
            for (Path p : (Iterable<Path>) files.filter(x -> x.toString().endsWith(".nbt"))::iterator) {
                String path = root.relativize(p).toString().replace('\\', '/');
                String id = "minecraft:" + path.substring(0, path.length() - 4);
                assertArrayEquals(NbtIo.toBytes(StructureTemplate.load(REG, id).toNbt(table), ""), NbtIo.toBytes(m.get(ResourceId.parse(id)).orElseThrow().toNbt(table), ""), id);
                n++;
            }
        }
        assertTrue(n > 1000, "본 모양 수 " + n);
    }
}

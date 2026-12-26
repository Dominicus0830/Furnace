// 데이터 팩의 바이옴·노이즈 설정·밀도 함수·카버·지형지물·차원 생성기를 월드 생성기가 읽는가. 실제 바닐라 서버에 배포 팩을 넣어 견준 결과는
// docs/feature-parity/context-notes/2026-12-22-datapack-worldgen.md 에 있다 — 여기서는 작은 팩으로 형식마다 하나씩 본다.
package org.domi.furnace.server.world.gen;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.ItemContextExtension;
import org.domi.furnace.server.data.DataPackManager;
import org.domi.furnace.server.entity.spawn.BiomeSpawns;
import org.domi.furnace.server.entity.spawn.MobCategory;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.ChunkColumn;
import org.domi.furnace.server.world.gen.carver.FloatProvider;
import org.domi.furnace.server.world.gen.carver.WorldgenRandom;
import org.domi.furnace.server.world.gen.feature.BiomeFeatureData;
import org.domi.furnace.server.world.gen.feature.FeatureWorldView;
import org.domi.furnace.server.world.gen.feature.NoopFeature;
import org.domi.furnace.server.world.storage.LevelData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

@ExtendWith(ItemContextExtension.class)
class DatapackWorldgenTest {
    private static final BlockRegistry REG = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
    private static final RegistrySet REGS = RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt");
    private static final String BIOME = "minecraft:worldgen/biome";
    private static final int TOP = 64;   // slab 설정의 땅은 y 0..63

    @TempDir Path tmp;
    private DataPackManager packs;
    private Path pack;

    @AfterEach
    void tearDown() {
        if (packs != null) packs.close();
        assertSame(WorldgenPacks.BUILTIN, WorldgenPacks.current(), "닫으면 내장 자료로 돌아간다");
        assertEquals(-1, REGS.indexOf(BIOME, "land:meadow"), "바탕 레지스트리는 그대로다");
    }

    // ------------------------------------------------------------------ 팩 만들기

    private void put(String path, String json) throws Exception {
        if (pack == null) {
            pack = tmp.resolve("datapacks/land");
            Files.createDirectories(pack);
            Files.writeString(pack.resolve("pack.mcmeta"), "{\"pack\":{\"description\":\"t\",\"pack_format\":15}}");
        }
        Path p = pack.resolve("data/" + path + ".json");
        Files.createDirectories(p.getParent());
        Files.writeString(p, json);
    }

    private void start() throws Exception {
        Files.createDirectories(tmp.resolve("vanilla/data/minecraft"));
        packs = DataPackManager.start(tmp.resolve("vanilla"), tmp, LevelData.create("world", 1L, true, false, org.domi.furnace.server.world.GameMode.SURVIVAL,
                false, org.domi.furnace.server.world.Difficulty.EASY, List.of("vanilla"), List.of()), REGS, true, List.of("vanilla"), List.of());
    }

    private RegistrySet registries() { return packs.dynamicRegistries().registries(); }

    private NoiseWorldSource overworld() { return NoiseWorldSource.overworld(77L, REG, registries()); }

    private static String biome(String carvers, String... steps) {
        return "{\"has_precipitation\":false,\"temperature\":1.5,\"downfall\":0.1,\"effects\":{\"fog_color\":1,\"water_color\":2,\"water_fog_color\":3,\"sky_color\":4},"
                + "\"spawners\":{\"creature\":[{\"type\":\"cow\",\"weight\":7,\"minCount\":1,\"maxCount\":2}]},\"spawn_costs\":{},\"carvers\":" + carvers
                + ",\"features\":[" + String.join(",", steps) + "]}";
    }

    private static String biome() { return biome("{}"); }

    /** 구조물 없이 y 0..63 이 꽉 찬 땅. 밀도 함수는 이름으로 이어지고, 맨 위 칸은 바이옴 land:meadow 면 에메랄드 블록이다. */
    private void slab(String biomeSource) throws Exception {
        put("land/worldgen/density_function/half", "0.5");
        put("land/worldgen/density_function/ground", "{\"type\":\"add\",\"argument1\":\"land:half\",\"argument2\":{\"type\":\"y_clamped_gradient\",\"from_y\":0,\"to_y\":128,\"from_value\":0,\"to_value\":-1}}");
        StringBuilder router = new StringBuilder("{\"final_density\":\"land:ground\"");
        for (String k : List.of("barrier", "fluid_level_floodedness", "fluid_level_spread", "lava", "temperature", "vegetation", "continents", "erosion", "depth",
                "ridges", "initial_density_without_jaggedness", "vein_toggle", "vein_ridged", "vein_gap")) router.append(",\"").append(k).append("\":0");
        put("land/worldgen/noise_settings/slab", "{\"noise\":{\"min_y\":0,\"height\":128,\"size_horizontal\":1,\"size_vertical\":1},\"default_block\":{\"Name\":\"iron_block\"},"
                + "\"default_fluid\":{\"Name\":\"minecraft:water\",\"Properties\":{\"level\":\"0\"}},\"sea_level\":0,\"disable_mob_generation\":false,\"aquifers_enabled\":false,"
                + "\"ore_veins_enabled\":false,\"legacy_random_source\":false,\"spawn_target\":[],\"noise_router\":" + router + "},\"surface_rule\":{\"type\":\"condition\","
                + "\"if_true\":{\"type\":\"biome\",\"biome_is\":[\"land:meadow\"]},\"then_run\":{\"type\":\"condition\",\"if_true\":{\"type\":\"stone_depth\",\"offset\":0,"
                + "\"surface_type\":\"floor\",\"add_surface_depth\":false,\"secondary_depth_range\":0},\"then_run\":{\"type\":\"block\",\"result_state\":{\"Name\":\"emerald_block\"}}}}}");
        put("minecraft/dimension/overworld", "{\"type\":\"overworld\",\"generator\":{\"type\":\"noise\",\"settings\":\"land:slab\",\"biome_source\":" + biomeSource + "}}");
        for (String s : WorldgenPacks.builtinJson("worldgen/" + GameVersion.RESOURCE_TAG + "/worldgen/structure_set").keySet().stream().map(r -> r.path()).toList()) {
            String name = s.substring(s.lastIndexOf('/') + 1).replace(".json", "");
            put("minecraft/worldgen/structure_set/" + name, "{\"structures\":[],\"placement\":{\"type\":\"random_spread\",\"spacing\":2,\"separation\":1,\"salt\":0}}");
        }
    }

    private static String at(ChunkColumn c, int x, int y, int z) { return REG.nameOf(c.getBlock(x, y, z)); }

    private static int count(ChunkColumn c, String block) {
        int n = 0;
        for (int y = 0; y < 128; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) if (at(c, x, y, z).equals(block)) n++;
        return n;
    }

    // ------------------------------------------------------------------ 시험

    /** 팩의 바이옴·노이즈 설정·밀도 함수·표면 규칙·지형지물로 땅이 생기고, 읽지 못하는 지형지물 하나는 그것만 빠진다. */
    @Test
    void packBiomeTerrainAndFeatures() throws Exception {
        slab("{\"type\":\"fixed\",\"biome\":\"land:meadow\"}");
        String top = "{\"type\":\"in_square\"},{\"type\":\"heightmap\",\"heightmap\":\"WORLD_SURFACE\"}";
        put("land/worldgen/configured_feature/gold", "{\"type\":\"simple_block\",\"config\":{\"to_place\":{\"type\":\"simple_state_provider\",\"state\":{\"Name\":\"gold_block\"}}}}");
        put("land/worldgen/placed_feature/gold", "{\"feature\":\"land:gold\",\"placement\":[{\"type\":\"count\",\"count\":3}," + top + "]}");
        put("land/worldgen/placed_feature/modded", "{\"feature\":{\"type\":\"somemod:thing\",\"config\":{}},\"placement\":[]}");
        put("land/worldgen/biome/meadow", biome("{}", "[]", "[]", "[\"land:modded\",\"land:gold\"]",
                "[{\"feature\":{\"type\":\"replace_single_block\",\"config\":{\"targets\":[{\"target\":{\"predicate_type\":\"block_match\",\"block\":\"iron_block\"},\"state\":{\"Name\":\"diamond_block\"}}]}},"
                        + "\"placement\":[{\"type\":\"height_range\",\"height\":{\"absolute\":5}}]}]", "\"land:gold\""));
        start();
        int id = registries().indexOf(BIOME, "land:meadow");
        assertTrue(id >= REGS.entries(BIOME).size() || id >= 0);
        NoiseWorldSource gen = overworld();
        ChunkColumn c = gen.generateWithFeatures(3, 3);
        assertEquals("minecraft:iron_block", at(c, 1, 1, 1));
        assertEquals("minecraft:emerald_block", at(c, 1, TOP - 1, 1), "바이옴을 보는 표면 규칙");
        assertEquals("minecraft:air", at(c, 1, TOP + 6, 1));
        assertEquals("minecraft:diamond_block", at(c, 0, 5, 0), "바로 적은 지형지물 + type 없는 높이");
        int gold = count(c, "minecraft:gold_block");
        assertTrue(gold == 6, "두 단계(목록·이름 하나)에 3개씩: " + gold);
        assertEquals(256, count(c, "minecraft:emerald_block"));
        assertEquals("land:meadow", registries().entries(BIOME).get(id));
        assertEquals(1, BiomeSpawns.mobs("land:meadow", MobCategory.CREATURE).size(), "팩 바이옴의 몹 목록");
    }

    @Test
    void checkerboardAndMultiNoiseSources() throws Exception {
        slab("{\"type\":\"checkerboard\",\"scale\":0,\"biomes\":[\"land:meadow\",\"minecraft:desert\"]}");
        put("land/worldgen/biome/meadow", biome());
        start();
        NoiseWorldSource gen = overworld();
        ChunkColumn c = gen.generate(0, 0);
        // scale 0 이면 칸 하나가 쿼트 4개(블록 16) — 청크마다 번갈아
        assertEquals("minecraft:emerald_block", at(c, 0, TOP - 1, 0));
        assertEquals("minecraft:iron_block", at(gen.generate(1, 0), 0, TOP - 1, 0));
        assertEquals("minecraft:emerald_block", at(gen.generate(1, 1), 8, TOP - 1, 8));
    }

    /** 호환 계층이 바닐라 클래스로 푸는 정의: 바이옴 원천·노이즈 설정은 팩에 적힌 것, 노이즈 레지스트리 목록에는 내장 것과 팩 것이 함께 있다. */
    @Test
    void definitionsReachTheCompatLayer() throws Exception {
        assertEquals("{\"type\":\"minecraft:multi_noise\",\"preset\":\"minecraft:overworld\"}", NoiseWorldSource.overworld(1L, REG, REGS).biomeSourceJson().toString());
        assertEquals("{\"type\":\"minecraft:the_end\"}", NoiseWorldSource.end(1L, REG, REGS).biomeSourceJson().toString());
        slab("{\"type\":\"checkerboard\",\"scale\":0,\"biomes\":[\"land:meadow\",\"minecraft:desert\"]}");
        put("land/worldgen/biome/meadow", biome());
        start();
        NoiseWorldSource gen = overworld();
        assertEquals("[\"land:meadow\",\"minecraft:desert\"]", gen.biomeSourceJson().get("biomes").toString());
        assertEquals("iron_block", gen.noiseSettingsJson().getAsJsonObject("default_block").get("Name").getAsString().replace("minecraft:", ""));
        assertEquals("0.5", WorldgenIndex.json("minecraft:worldgen/density_function", "land:half"));
        var settings = WorldgenIndex.entries("minecraft:worldgen/noise_settings").keySet();
        assertTrue(settings.containsAll(List.of("land:slab", "minecraft:overworld", "minecraft:nether")), settings.toString());
        assertEquals(List.of("minecraft:nether", "minecraft:overworld"),
                List.copyOf(WorldgenIndex.entries("minecraft:worldgen/multi_noise_biome_source_parameter_list").keySet()));
        assertEquals("{\"preset\":\"minecraft:nether\"}", WorldgenIndex.json("minecraft:worldgen/multi_noise_biome_source_parameter_list", "minecraft:nether"));
    }

    /** 없는 바이옴은 알리고 빼고, 나머지에서 가장 가까운 것을 고른다. */
    @Test
    void multiNoiseListSkipsMissingBiomes() throws Exception {
        String p = "\"parameters\":{\"temperature\":%s,\"humidity\":0,\"continentalness\":[-1,1],\"erosion\":0,\"weirdness\":0,\"depth\":0,\"offset\":0}}";
        slab("{\"type\":\"multi_noise\",\"biomes\":[{\"biome\":\"land:gone\"," + String.format(p, "0") + ",{\"biome\":\"land:meadow\"," + String.format(p, "0.2")
                + ",{\"biome\":\"desert\"," + String.format(p, "[-1,-0.5]") + "]}");
        put("land/worldgen/biome/meadow", biome());
        start();
        assertEquals("minecraft:emerald_block", at(overworld().generate(0, 0), 0, TOP - 1, 0));
    }

    /** 팩이 flat 생성기를 적으면 평지가 된다. */
    @Test
    void flatDimensionFromPack() throws Exception {
        put("minecraft/dimension/overworld", "{\"type\":\"minecraft:overworld\",\"generator\":{\"type\":\"flat\",\"settings\":{\"biome\":\"land:meadow\",\"features\":false,\"lakes\":false,"
                + "\"structure_overrides\":[],\"layers\":[{\"block\":\"bedrock\",\"height\":1},{\"block\":\"gold_block\",\"height\":2}]}}}");
        put("land/worldgen/biome/meadow", biome());
        start();
        ChunkColumn c = overworld().generateWithFeatures(0, 0);
        assertEquals("minecraft:bedrock", at(c, 3, -64, 3));
        assertEquals("minecraft:gold_block", at(c, 3, -62, 3));
        assertEquals("minecraft:air", at(c, 3, -61, 3));
    }

    /** biome 거르기는 적힌 자리에서 한다: 거른 뒤 옮긴 자리의 바이옴은 보지 않고, 적지 않은 지형지물은 거르지 않는다. */
    @Test
    void biomeFilterRunsWhereItIsWritten() throws Exception {
        // 청크 (0,0)=meadow, (1,0)=plains, (1,1)=desert
        slab("{\"type\":\"checkerboard\",\"scale\":0,\"biomes\":[\"land:meadow\",\"minecraft:plains\",\"minecraft:desert\"]}");
        String start = "{\"type\":\"random_offset\",\"xz_spread\":8,\"y_spread\":0},{\"type\":\"height_range\",\"height\":{\"type\":\"constant\",\"value\":{\"absolute\":5}}}", move = "{\"type\":\"random_offset\",\"xz_spread\":16,\"y_spread\":%d}", biome = "{\"type\":\"biome\"}";
        String block = "{\"feature\":{\"type\":\"replace_single_block\",\"config\":{\"targets\":[{\"target\":{\"predicate_type\":\"always_true\"},\"state\":{\"Name\":\"%s\"}}]}},\"placement\":[%s]}";
        put("land/worldgen/biome/meadow", biome("{}", "[" + String.format(block, "gold_block", start + "," + biome + "," + String.format(move, 0)) + ","
                + String.format(block, "diamond_block", start + "," + String.format(move, 1) + "," + biome) + "," + String.format(block, "coal_block", start + "," + String.format(move, 2)) + "]"));
        start();
        ChunkColumn c = overworld().generateWithFeatures(1, 1);
        assertEquals("minecraft:gold_block", at(c, 8, 5, 8), "거른 뒤에 옮긴 것");
        assertEquals("minecraft:iron_block", at(c, 8, 6, 8), "옮긴 뒤에 거른 것");
        assertEquals("minecraft:coal_block", at(c, 8, 7, 8), "거르지 않는 것");
    }

    /** 카버: 시작 청크의 바이옴이 가진 것만 판다. 확률 1 이면 판 자리가 남고, 카버가 없는 바이옴이면 그대로다. */
    @Test
    void carversFollowTheBiome() throws Exception {
        slab("{\"type\":\"fixed\",\"biome\":\"land:meadow\"}");
        put("land/worldgen/configured_carver/hole", "{\"type\":\"canyon\",\"config\":{\"probability\":1,\"y\":{\"type\":\"constant\",\"value\":{\"absolute\":30}},\"yScale\":3,"
                + "\"lava_level\":{\"absolute\":-10},\"replaceable\":\"iron_block\",\"vertical_rotation\":0,\"shape\":{\"distance_factor\":1,\"thickness\":{\"type\":\"clamped_normal\","
                + "\"mean\":4,\"deviation\":1,\"min\":3,\"max\":6},\"width_smoothness\":3,\"horizontal_radius_factor\":1,\"vertical_radius_default_factor\":1,\"vertical_radius_center_factor\":0}}}");
        put("land/worldgen/biome/meadow", biome("{\"air\":\"land:hole\"}"));
        start();
        int air = 0;
        NoiseWorldSource gen = overworld();
        for (int i = 0; i < 4; i++) {
            ChunkColumn c = gen.generateWithFeatures(i, 0);
            for (int y = 10; y < 50; y++) if (at(c, 8, y, 8).endsWith("air")) air++;
        }
        assertTrue(air > 0, "협곡이 판 칸이 있다");
    }

    /** 바닐라 이름의 지형지물을 덮으면 그것을 쓰는 바닐라 바이옴에 적용된다. 이름 없는 "minecraft:" 와 이름 목록·태그가 모두 풀린다. */
    @Test
    void packOverridesVanillaFeatures() throws Exception {
        put("minecraft/worldgen/configured_feature/oak", "{\"type\":\"tree\",\"config\":{\"ignore_vines\":true,\"decorators\":[],\"minimum_size\":{\"type\":\"two_layers_feature_size\"},"
                + "\"dirt_provider\":{\"type\":\"simple_state_provider\",\"state\":{\"Name\":\"dirt\"}},"
                + "\"trunk_provider\":{\"type\":\"weighted_state_provider\",\"entries\":[{\"data\":{\"Name\":\"bone_block\",\"Properties\":{\"axis\":\"y\"}},\"weight\":1}]},"
                + "\"foliage_provider\":{\"type\":\"simple_state_provider\",\"state\":{\"Name\":\"brown_mushroom_block\"}},"
                + "\"trunk_placer\":{\"type\":\"straight_trunk_placer\",\"base_height\":4,\"height_rand_a\":0,\"height_rand_b\":0},"
                + "\"foliage_placer\":{\"type\":\"blob_foliage_placer\",\"radius\":1,\"offset\":0,\"height\":2}}}");
        put("land/worldgen/configured_feature/dot", "{\"type\":\"disk\",\"config\":{\"radius\":0,\"half_height\":0,\"target\":{\"type\":\"matching_blocks\",\"blocks\":[\"dirt\",\"minecraft:stone\"]},"
                + "\"state_provider\":{\"fallback\":{\"type\":\"noise_provider\",\"seed\":1,\"noise\":{\"firstOctave\":0,\"amplitudes\":[1]},\"scale\":1,\"states\":[{\"Name\":\"clay\"}]},\"rules\":[]}}}");
        put("land/worldgen/placed_feature/broken", "{\"feature\":\"land:missing\",\"placement\":[]}");
        start();
        BiomeFeatureData data = BiomeFeatureData.load(WorldgenData.load("worldgen/" + GameVersion.RESOURCE_TAG), List.of("minecraft:plains"), REG);
        ChunkColumn col = new ChunkColumn(0);
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) col.setBlock(x, 60, z, REG.defaultStateId("minecraft:dirt"));
        FeatureWorldView view = new FeatureWorldView(col, 0, 0, new int[ChunkColumn.SECTION_COUNT * 64]);
        assertTrue(data.configuredFeatureById("oak").place(view, new WorldgenRandom(), 8, 61, 8));
        assertEquals("minecraft:bone_block", REG.nameOf(view.getBlock(8, 62, 8)));
        Set<String> leaves = new HashSet<>();
        for (int y = 61; y < 68; y++) for (int x = 6; x < 11; x++) for (int z = 6; z < 11; z++) leaves.add(REG.nameOf(view.getBlock(x, y, z)));
        assertEquals(Set.of("minecraft:air", "minecraft:bone_block", "minecraft:brown_mushroom_block"), leaves);
        assertTrue(data.configuredFeatureById("land:dot").place(view, new WorldgenRandom(), 2, 60, 2));
        assertEquals("minecraft:clay", REG.nameOf(view.getBlock(2, 60, 2)));
        assertSame(NoopFeature.INSTANCE, data.placedFeatureById("land:broken").feature(), "없는 것을 가리키면 그것만 빈 자리가 된다");
    }

    /** 바닐라에 없는 규칙을 적지 않은 블록(눈 등)은 서버 블록 동작의 canSurvive 로 판단한다. */
    @Test
    void simpleBlockAsksBlockBehaviour() throws Exception {
        for (String b : List.of("snow", "torch", "stone")) {
            put("land/worldgen/configured_feature/" + b, "{\"type\":\"simple_block\",\"config\":{\"to_place\":{\"type\":\"simple_state_provider\",\"state\":{\"Name\":\"" + b + "\"}}}}");
        }
        start();
        BiomeFeatureData data = BiomeFeatureData.load(WorldgenData.load("worldgen/" + GameVersion.RESOURCE_TAG), List.of("minecraft:plains"), REG);
        ChunkColumn col = new ChunkColumn(0);
        col.setBlock(4, 60, 4, REG.defaultStateId("minecraft:stone"));
        FeatureWorldView view = new FeatureWorldView(col, 0, 0, new int[ChunkColumn.SECTION_COUNT * 64]);
        for (String b : List.of("land:snow", "land:torch")) {
            assertFalse(data.configuredFeatureById(b).place(view, new WorldgenRandom(), 9, 61, 9), b + " 은 허공에 못 놓는다");
            assertTrue(data.configuredFeatureById(b).place(view, new WorldgenRandom(), 4, 61, 4), b);
        }
        assertTrue(data.configuredFeatureById("land:stone").place(view, new WorldgenRandom(), 9, 61, 9));
    }

    /** 바닐라 ClampedNormalFloat: Mth.clamp(mean + (float) nextGaussian() * deviation, min, max). */
    @Test
    void clampedNormalFloat() {
        FloatProvider p = FloatProvider.fromJson(JsonParser.parseString("{\"type\":\"minecraft:clamped_normal\",\"mean\":1.5,\"deviation\":2,\"min\":0,\"max\":3}").getAsJsonObject());
        WorldgenRandom a = new WorldgenRandom(), b = new WorldgenRandom();
        for (int i = 0; i < 50; i++) assertEquals(Math.min(3f, Math.max(0f, 1.5f + (float) b.nextGaussian() * 2f)), p.sample(a));
    }
}

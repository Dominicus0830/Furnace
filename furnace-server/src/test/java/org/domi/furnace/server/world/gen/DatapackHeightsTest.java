// 데이터 팩이 바꾼 차원 타입(월드 높이·규칙)을 기본 월드·생성기·빛·저장·클라이언트 레지스트리가 쓰는가. 공식 서버와 칸 단위로 견준 결과는
// docs/feature-parity/context-notes/2026-12-22-datapack-heights.md 에 있다.
package org.domi.furnace.server.world.gen;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.ItemContextExtension;
import org.domi.furnace.server.data.DataPackManager;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.ChunkColumn;
import org.domi.furnace.server.world.DimensionType;
import org.domi.furnace.server.world.anvil.AnvilChunkCodec;
import org.domi.furnace.server.world.storage.LevelData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

@ExtendWith(ItemContextExtension.class)
class DatapackHeightsTest {
    private static final BlockRegistry REG = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
    private static final RegistrySet REGS = RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt");
    private static final String TYPE = "minecraft:dimension_type";

    @TempDir Path tmp;
    private DataPackManager packs;

    @AfterEach
    void tearDown() {
        if (packs != null) packs.close();
        assertEquals(DimensionType.ALL, DimensionType.levels(), "닫으면 내장 높이로 돌아간다");
        assertSame(DimensionType.OVERWORLD, DimensionType.byLevelKey("minecraft:overworld"));
    }

    private void put(String path, String json) throws Exception {
        Path pack = tmp.resolve("datapacks/tall");
        Files.createDirectories(pack);
        Files.writeString(pack.resolve("pack.mcmeta"), "{\"pack\":{\"description\":\"t\",\"pack_format\":15}}");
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

    private static String type(int minY, int height, String more) {
        return "{\"ambient_light\":0.25,\"bed_works\":false,\"coordinate_scale\":2,\"effects\":\"the_end\",\"has_ceiling\":false,\"has_raids\":true,\"has_skylight\":true,"
                + "\"infiniburn\":\"#infiniburn_nether\",\"logical_height\":" + height + ",\"min_y\":" + minY + ",\"height\":" + height
                + ",\"monster_spawn_block_light_limit\":3,\"monster_spawn_light_level\":{\"type\":\"uniform\",\"min_inclusive\":1,\"max_inclusive\":5},\"natural\":true,"
                + "\"piglin_safe\":true,\"respawn_anchor_works\":false,\"ultrawarm\":false" + more + "}";
    }

    private static JsonObject overworldNoise(int minY, int height) throws Exception {
        String path = "worldgen/" + GameVersion.RESOURCE_TAG + "/noise_settings/overworld.json";
        try (var in = new InputStreamReader(DatapackHeightsTest.class.getClassLoader().getResourceAsStream(path), StandardCharsets.UTF_8)) {
            JsonObject o = JsonParser.parseReader(in).getAsJsonObject();
            o.getAsJsonObject("noise").addProperty("min_y", minY);
            o.getAsJsonObject("noise").addProperty("height", height);
            return o;
        }
    }

    private static String at(ChunkColumn c, int x, int y, int z) { return REG.nameOf(c.getBlock(x, y, z)); }

    private static int biome(ChunkColumn c, int qx, int y, int qz) { return c.sectionForRead((y - c.minY()) >> 4).getBiome(qx, (y >> 2) & 3, qz); }

    private static int[] blocks(ChunkColumn c, int minY, int maxY) {
        int[] out = new int[(maxY - minY) * 256];
        for (int i = 0; i < out.length; i++) out[i] = c.getBlock(i & 15, minY + (i >> 8), (i >> 4) & 15);
        return out;
    }

    // ------------------------------------------------------------------ 시험

    /** 내장 타입을 덮으면 그 차원의 모든 값이 바뀌고, 클라이언트에 값이 실려 간다(번호는 그대로). */
    @Test
    void overriddenTypeReachesLevelAndClient() throws Exception {
        put("minecraft/dimension_type/overworld", type(-128, 640, ""));
        start();
        DimensionType t = DimensionType.byLevelKey("minecraft:overworld");
        assertEquals(-128, t.minY());
        assertEquals(512, t.maxY());
        assertEquals("minecraft:overworld", t.typeKey());
        assertTrue(t.sameLevel(DimensionType.OVERWORLD));
        assertEquals("minecraft:infiniburn_nether", t.infiniburn());
        assertEquals(List.of(false, true, 1, 5, 3, 2.0, -1L), List.of(t.bedWorks(), t.piglinSafe(), t.monsterSpawnLightMin(), t.monsterSpawnLightMax(),
                t.monsterSpawnBlockLightLimit(), t.coordinateScale(), t.fixedTime()));
        assertSame(DimensionType.NETHER, DimensionType.byLevelKey("minecraft:the_nether"), "다른 차원은 그대로");
        assertEquals(REGS.entries(TYPE), registries().entries(TYPE));
        NbtCompound sent = registries().data(TYPE, "minecraft:overworld");
        assertEquals(-128, sent.getInt("min_y"));
        assertEquals(640, sent.getInt("height"));
        assertEquals("minecraft:the_end", sent.getString("effects"));
    }

    /** dimension/overworld.json 의 type 이 팩의 새 타입을 가리키면 그것을 쓴다. */
    @Test
    void dimensionPointsAtNewType() throws Exception {
        put("tall/dimension_type/roomy", type(-256, 1024, ",\"fixed_time\":6000"));
        put("minecraft/dimension/overworld", "{\"type\":\"tall:roomy\",\"generator\":{\"type\":\"noise\",\"settings\":\"overworld\",\"biome_source\":{\"type\":\"multi_noise\",\"preset\":\"overworld\"}}}");
        put("minecraft/dimension/the_end", "{\"type\":\"overworld_caves\",\"generator\":{\"type\":\"noise\",\"settings\":\"end\",\"biome_source\":{\"type\":\"the_end\"}}}");
        put("minecraft/dimension/the_nether", "{\"type\":\"tall:gone\",\"generator\":{\"type\":\"noise\",\"settings\":\"nether\",\"biome_source\":{\"type\":\"multi_noise\",\"preset\":\"nether\"}}}");
        start();
        DimensionType t = DimensionType.byLevelKey("minecraft:overworld");
        assertEquals("tall:roomy", t.typeKey());
        assertEquals(6000L, t.fixedTime());
        assertEquals(1024, t.height());
        assertEquals(REGS.entries(TYPE).size(), registries().indexOf(TYPE, "tall:roomy"), "새 타입은 끝에 붙는다");
        DimensionType end = DimensionType.byLevelKey("minecraft:the_end");
        assertEquals("minecraft:overworld_caves", end.typeKey());
        assertEquals("minecraft:the_end", end.levelKey());
        assertEquals(NoiseWorldSource.Dimension.END, end.gen(), "저장 폴더는 그 차원 것");
        assertSame(DimensionType.NETHER, DimensionType.byLevelKey("minecraft:the_nether"), "모르는 타입이면 알리고 내장 타입");
    }

    @Test
    void invalidTypesAreDropped() throws Exception {
        put("minecraft/dimension_type/overworld", type(-64, 100, ""));   // 16의 배수가 아니다
        put("minecraft/dimension_type/the_end", type(0, 4080, ""));
        put("minecraft/dimension_type/the_nether", "{\"height\":256}");
        start();
        assertEquals(DimensionType.ALL, DimensionType.levels());
        assertFalse(registries().hasData(TYPE));
    }

    /** 월드만 커지면 땅은 그대로이고 위아래가 공기다. */
    @Test
    void roomierWorldKeepsTerrain() throws Exception {
        ChunkColumn before = NoiseWorldSource.overworld(77L, REG, REGS).generateWithCarvers(4, -9);
        put("minecraft/dimension_type/overworld", type(-256, 1024, ""));
        start();
        NoiseWorldSource gen = NoiseWorldSource.overworld(77L, REG, registries());
        ChunkColumn c = gen.generateWithCarvers(4, -9);
        assertEquals(-256, c.minY());
        assertEquals(767, c.maxY());
        assertArrayEquals(blocks(before, -64, 320), blocks(c, -64, 320));
        for (int s : blocks(c, -256, -64)) assertEquals(0, s);
        for (int s : blocks(c, 320, 768)) assertEquals(0, s);
        // 바이옴 칸도 같은 높이면 같고, 노이즈 아래 칸은 공식 서버처럼 그 높이의 깊이로 고른다(장식 목록이 거기서도 나온다)
        for (int y = -64; y < 320; y += 4) for (int q = 0; q < 16; q++) assertEquals(biome(before, q & 3, y, q >> 2), biome(c, q & 3, y, q >> 2), "y " + y);
        for (int y = -256; y < 768; y += 4) {
            assertEquals(gen.storedBiomeAtQuart(4 * 4 + 1, y >> 2, -9 * 4 + 2), registries().entries("minecraft:worldgen/biome").get(biome(c, 1, y, 2)), "y " + y);
        }
        NoiseWorldSource copy = gen.freshCopy(78L);
        assertEquals(-256, copy.levelMinY());
        assertEquals(768, copy.levelMaxY());
    }

    /** 노이즈까지 깊어지면 기반암이 새 바닥에 있고 땅이 이어진다. 바닥 아래로 내려간 저장 청크도 되읽는다. */
    @Test
    void deeperNoiseAndStorage() throws Exception {
        put("minecraft/dimension_type/overworld", type(-128, 640, ""));
        put("minecraft/worldgen/noise_settings/overworld", overworldNoise(-128, 640).toString());
        start();
        NoiseWorldSource gen = NoiseWorldSource.overworld(77L, REG, registries());
        ChunkColumn c = gen.generateWithFeatures(4, -9);
        assertEquals("minecraft:bedrock", at(c, 3, -128, 3));
        assertNotEquals("minecraft:bedrock", at(c, 3, -64, 3));
        assertNotEquals("minecraft:air", at(c, 3, -120, 3));
        AnvilChunkCodec tall = new AnvilChunkCodec(REG, null, registries().entries("minecraft:worldgen/biome"), 0, -128, 40);
        NbtCompound nbt = tall.toNbt(c, 4, -9);
        assertArrayEquals(blocks(c, -128, 512), blocks(tall.fromNbt(nbt), -128, 512));

        // 팩을 뺀 월드가 같은 청크를 읽으면 겹치는 높이만 남고, 하이트맵은 새 최저 높이로 다시 센다
        ChunkColumn low = new AnvilChunkCodec(REG, null, registries().entries("minecraft:worldgen/biome"), 0, -64, 24).fromNbt(nbt);
        assertArrayEquals(blocks(c, -64, 320), blocks(low, -64, 320));
        assertEquals(c.surfaceBlockY(5, 5), low.surfaceBlockY(5, 5));
    }

    /** 노이즈보다 낮은 월드는 겹치는 만큼만 채운다. */
    @Test
    void shorterWorldClampsNoise() throws Exception {
        put("minecraft/dimension_type/overworld", type(0, 256, ""));
        start();
        NoiseWorldSource gen = NoiseWorldSource.overworld(77L, REG, registries());
        ChunkColumn c = gen.generateWithFeatures(4, -9);
        assertEquals(0, c.minY());
        assertEquals("minecraft:bedrock", at(c, 3, 0, 3), "above_bottom 0 은 월드 바닥");
        assertEquals(-64, gen.minY(), "ChunkGenerator.getMinY 는 자르지 않은 값");
        assertEquals(0, gen.contextMinY());
        assertEquals(256, gen.contextDepth());
    }

    /** 구조물은 월드의 맨 아래 층을 건드리지 않는다(바닐라 getWritableArea) — 바닥이 0 으로 올라온 월드에서 폐광이 기반암을 지나는 청크. */
    @Test
    void structuresKeepTheBottomLayer() throws Exception {
        put("minecraft/dimension_type/overworld", type(0, 256, ""));
        start();
        ChunkColumn c = NoiseWorldSource.overworld(987654321L, REG, registries()).generateWithFeatures(213, -692);
        for (int i = 0; i < 256; i++) assertEquals("minecraft:bedrock", at(c, i & 15, 0, i >> 4));
    }
}

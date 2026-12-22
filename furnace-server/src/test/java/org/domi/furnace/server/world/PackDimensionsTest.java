// 데이터 팩이 더한 차원(PackDimensions): 정의 읽기, level.dat 에 남기기, 팩을 뺀 뒤, 저장 폴더, Paper 폴더에서 가져오기.
package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.ItemContextExtension;
import org.domi.furnace.server.data.DataPackManager;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.gen.NoiseWorldSource;
import org.domi.furnace.server.world.storage.BukkitWorldImport;
import org.domi.furnace.server.world.storage.LevelData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

@ExtendWith(ItemContextExtension.class)
class PackDimensionsTest {

    private static final BlockRegistry REG = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
    private static final RegistrySet REGS = RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt");
    private static final String FLAT = "{\"type\":\"flat\",\"settings\":{\"biome\":\"desert\",\"layers\":[{\"block\":\"bedrock\",\"height\":1},{\"block\":\"sandstone\",\"height\":3}],\"features\":false,\"lakes\":false}}";
    private static final String OVERWORLD = "{\"type\":\"noise\",\"settings\":\"overworld\",\"biome_source\":{\"type\":\"multi_noise\",\"preset\":\"overworld\"}}";

    @TempDir Path tmp;
    private DataPackManager packs;
    private int worlds;

    @AfterEach
    void close() { if (packs != null) packs.close(); }

    private static LevelData level() {
        return LevelData.create("world", 1L, true, false, GameMode.SURVIVAL, false, Difficulty.EASY, List.of("vanilla"), List.of());
    }

    /** files: 경로(data/ 아래)와 내용이 번갈아. */
    private List<PackDimensions.Stem> start(LevelData level, String... files) throws Exception {
        if (packs != null) packs.close();
        Path world = tmp.resolve("w" + worlds++), pack = world.resolve("datapacks/p");
        Files.createDirectories(pack);
        Files.writeString(pack.resolve("pack.mcmeta"), "{\"pack\":{\"pack_format\":48,\"description\":\"\"}}");
        for (int i = 0; i < files.length; i += 2) {
            Path f = pack.resolve("data/" + files[i] + ".json");
            Files.createDirectories(f.getParent());
            Files.writeString(f, files[i + 1]);
        }
        Path vanilla = tmp.resolve("vanilla");
        Files.createDirectories(vanilla.resolve("data/minecraft"));
        packs = DataPackManager.start(vanilla, world, level, REGS, true, List.of("vanilla"), List.of());
        return PackDimensions.load(level, packs.dynamicRegistries().registries());
    }

    private static String dim(String type, String generator) { return "{\"type\":\"" + type + "\",\"generator\":" + generator + "}"; }

    private static String type(int minY, int height) {
        return "{\"ambient_light\":0,\"bed_works\":true,\"coordinate_scale\":4,\"has_ceiling\":false,\"has_raids\":true,\"has_skylight\":true,\"height\":" + height
                + ",\"infiniburn\":\"#infiniburn_overworld\",\"logical_height\":" + height + ",\"min_y\":" + minY
                + ",\"monster_spawn_block_light_limit\":0,\"monster_spawn_light_level\":0,\"natural\":true,\"piglin_safe\":false,\"respawn_anchor_works\":false,\"ultrawarm\":false}";
    }

    @Test
    void packDimensionsComeUpInFileOrderWithTheirOwnTypeAndFolder() throws Exception {
        LevelData level = level();
        var stems = start(level, "sky/dimension/flat", dim("overworld", FLAT), "sky/dimension/deep/one", dim("sky:tall", OVERWORLD),
                "sky/dimension_type/tall", type(-128, 512), "minecraft/dimension/overworld", dim("overworld", OVERWORLD),
                "sky/dimension/grid", dim("the_end", "{\"type\":\"debug\"}"),
                "sky/dimension/broken", dim("sky:gone", FLAT));
        assertEquals(List.of("sky:deep/one", "sky:flat", "sky:grid"), stems.stream().map(s -> s.type().levelKey()).toList());
        DimensionType deep = stems.get(0).type();
        assertEquals("sky:tall", deep.typeKey());
        assertEquals(-128, deep.minY());
        assertEquals(4.0, deep.coordinateScale());
        assertTrue(deep.packLevel());
        assertEquals(Path.of("w/dimensions/sky/deep/one"), deep.storageDir(Path.of("w")));
        assertEquals("world_sky_deep/one", DefaultWorldGenerators.worldName("world", "sky:deep/one"));
        assertNull(stems.get(2).generator(), "모든 블록 상태 격자");
        assertNull(DimensionType.byLevelKey("sky:flat"), "기본 차원 셋에는 들지 않는다");

        var gen = NoiseWorldSource.of(stems.get(1).generator(), 5L, REG, packs.dynamicRegistries().registries(), stems.get(1).type().levelHeight());
        assertTrue(gen.isFlat());
        ChunkColumn c = gen.generateWithFeatures(3, 3);
        assertEquals("minecraft:bedrock", REG.nameOf(c.getBlock(1, -64, 1)));
        assertEquals("minecraft:sandstone", REG.nameOf(c.getBlock(1, -61, 1)));
        assertEquals("minecraft:air", REG.nameOf(c.getBlock(1, -60, 1)));
    }

    /** 팩이 오버월드 생성기를 바꿔도 팩의 다른 차원은 자기 정의를 쓴다. */
    @Test
    void ownDefinitionBeatsTheOverworldOverride() throws Exception {
        var stems = start(level(), "minecraft/dimension/overworld", dim("overworld", FLAT), "sky/dimension/normal", dim("overworld", OVERWORLD));
        RegistrySet regs = packs.dynamicRegistries().registries();
        assertTrue(NoiseWorldSource.overworld(5L, REG, regs).isFlat());
        assertFalse(NoiseWorldSource.of(stems.get(0).generator(), 5L, REG, regs, stems.get(0).type().levelHeight()).isFlat());
    }

    /** 바닐라처럼 level.dat 에 남아, 팩을 빼도 바닐라 자료만 쓰는 차원은 그대로 뜬다. 팩 타입을 쓰던 차원은 뜨지 않지만 정의는 남는다. */
    @Test
    void storedDimensionsOutliveThePack() throws Exception {
        LevelData level = level();
        String points = "{\"type\":\"noise\",\"settings\":\"overworld\",\"biome_source\":{\"type\":\"multi_noise\",\"biomes\":[{\"biome\":\"plains\",\"parameters\":"
                + "{\"temperature\":[-1,0.5],\"humidity\":0,\"continentalness\":[-1,1],\"erosion\":[-0.5,1.0],\"depth\":0,\"weirdness\":0,\"offset\":0}}]}}";
        start(level, "sky/dimension/flat", dim("overworld", FLAT), "sky/dimension/points", dim("overworld", points),
                "sky/dimension/deep", dim("sky:tall", OVERWORLD), "sky/dimension_type/tall", type(-128, 512));
        LevelData again = LevelData.fromNbt(level.toNbt(0L));
        assertTrue(again.dimensionKeys().containsAll(List.of("minecraft:overworld", "sky:flat", "sky:points", "sky:deep")));
        var stems = start(again);
        assertEquals(java.util.Set.of("sky:flat", "sky:points"), stems.stream().map(s -> s.type().levelKey()).collect(java.util.stream.Collectors.toSet()));
        assertTrue(again.dimensionKeys().contains("sky:deep"));
    }

    @Test
    void foldersFollowPaper() throws Exception {
        var type = start(level(), "sky/dimension/flat", dim("overworld", FLAT)).get(0).type();
        Path main = tmp.resolve("world"), old = main.resolve("dimensions/sky/flat/region"), world = tmp.resolve("world_sky_flat");
        Files.createDirectories(old);
        Files.writeString(old.resolve("r.0.0.mca"), "x");
        var at = BukkitWorldImport.runPack(tmp, "world", main, type, level(), true);
        assertEquals(new BukkitWorldImport.Placement(world, BukkitWorldImport.Outcome.MOVED), at);
        assertEquals("x", Files.readString(type.storageDir(world).resolve("region/r.0.0.mca")));
        assertFalse(Files.exists(old));
        assertEquals(BukkitWorldImport.Outcome.NONE, BukkitWorldImport.runPack(tmp, "world", main, type, level(), true).outcome());
    }
}

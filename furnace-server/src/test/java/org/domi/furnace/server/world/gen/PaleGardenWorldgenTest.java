// 1.21.3 창백한 정원: winter_drop 팩을 켠 월드만 오버월드 바이옴 목록이 바뀌고, 그 바이옴에서 창백한 참나무·크리킹 심장·창백한 이끼가 생긴다.
package org.domi.furnace.server.world.gen;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.ItemContextExtension;
import org.domi.furnace.server.data.DataPackManager;
import org.domi.furnace.server.data.FeatureFlags;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.ChunkColumn;
import org.domi.furnace.server.world.storage.LevelData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

@ExtendWith(ItemContextExtension.class)
class PaleGardenWorldgenTest {
    private static final BlockRegistry REG = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
    private static final RegistrySet REGS = RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt");
    private static final Path VANILLA = Path.of("../tools/vanilla-data/server-" + GameVersion.MINECRAFT);
    private static final String BIOME = "minecraft:worldgen/biome";

    @TempDir Path tmp;

    private DataPackManager start(List<String> enabled) throws Exception {
        return DataPackManager.start(VANILLA, tmp, LevelData.create("world", 1L, true, false, org.domi.furnace.server.world.GameMode.SURVIVAL,
                false, org.domi.furnace.server.world.Difficulty.EASY, enabled, List.of()), REGS, true, enabled, List.of());
    }

    @Test
    void onlyWinterDropWorldsGetPaleGarden() throws Exception {
        try (DataPackManager packs = start(List.of("vanilla"))) {
            RegistrySet regs = packs.dynamicRegistries().registries();
            assertEquals(-1, regs.indexOf(BIOME, "minecraft:pale_garden"));
        }
        try (DataPackManager packs = start(List.of("vanilla", "winter_drop"))) {
            RegistrySet regs = packs.dynamicRegistries().registries();
            int pale = regs.indexOf(BIOME, "minecraft:pale_garden");
            assertTrue(pale >= 0);
            assertTrue(NoiseWorldSource.overworld(1L, REG, regs).possibleBiomeIds().contains(pale), "팩이 덮은 오버월드 바이옴 목록");
        } finally {
            FeatureFlags.install(java.util.Set.of(FeatureFlags.VANILLA));
        }
    }

    @Test
    void paleGardenGrowsPaleOaksMossAndHearts() throws Exception {
        try (DataPackManager packs = start(List.of("vanilla", "winter_drop"))) {
            RegistrySet regs = packs.dynamicRegistries().registries();
            NoiseWorldSource gen = NoiseWorldSource.overworld(77L, REG, regs, "minecraft:overworld", "minecraft:pale_garden");
            Map<String, Integer> counts = new HashMap<>();
            for (int cx = 0; cx < 6; cx++) {
                for (int cz = 0; cz < 6; cz++) {
                    ChunkColumn c = gen.generateWithFeatures(cx, cz);
                    for (int y = 40; y < 180; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                        String name = REG.nameOf(c.getBlock(x, y, z));
                        if (name.contains("pale") || name.contains("creaking")) counts.merge(name, 1, Integer::sum);
                        if (name.equals("minecraft:pale_moss_carpet")) {
                            var side = org.domi.furnace.server.block.B.prop("west");
                            if (side.valueName(c.getBlock(x, y, z)).equals("tall")) counts.merge("tall_side", 1, Integer::sum);
                        }
                    }
                }
            }
            System.out.println("pale garden " + counts);
            for (String block : List.of("minecraft:pale_oak_log", "minecraft:pale_oak_leaves", "minecraft:creaking_heart",
                    "minecraft:pale_hanging_moss", "minecraft:pale_moss_carpet", "minecraft:pale_moss_block",
                    "tall_side")) {   // 나무를 놓은 뒤의 모양 갱신이 위로 자란 면을 tall 로 바꾼다(바닐라 대조로 잡음)
                assertTrue(counts.getOrDefault(block, 0) > 0, block + " 없음: " + counts);
            }
        } finally {
            FeatureFlags.install(java.util.Set.of(FeatureFlags.VANILLA));
        }
    }
}

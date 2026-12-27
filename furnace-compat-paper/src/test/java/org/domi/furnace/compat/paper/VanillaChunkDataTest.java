package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.domi.furnace.server.world.gen.NoiseWorldSource;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** createVanillaChunkData: 월드를 건드리지 않고 바닐라 생성기로 만든 청크. */
class VanillaChunkDataTest {

    @Test
    void noiseWorldChunk() {
        try (var server = FurnaceTestServer.builder().failFast(false)
                .generator((blocks, registries) -> NoiseWorldSource.overworld(12345L, blocks, registries), 100).start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            var world = Bukkit.getWorlds().get(0);
            var data = Bukkit.createVanillaChunkData(world, 40, 40);   // 올라오지 않은 먼 청크
            assertEquals(Material.BEDROCK, data.getType(0, data.getMinHeight(), 0));
            assertEquals(Material.AIR, data.getType(0, data.getMaxHeight() - 1, 0));
            int stone = 0;
            for (int y = 0; y < 40; y++) if (data.getType(8, y, 8) == Material.STONE) stone++;
            assertTrue(stone > 0, "지형이 있어야 한다");
            assertFalse(world.isChunkLoaded(40, 40), "월드는 그대로다");
        }
    }

    @Test
    void flatWorldChunk() {
        try (var server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            var data = Bukkit.createVanillaChunkData(Bukkit.getWorlds().get(0), 3, 3);
            assertEquals(Material.BEDROCK, data.getType(5, data.getMinHeight(), 5));
            assertEquals(Material.GRASS_BLOCK, data.getType(5, data.getMinHeight() + 3, 5));
        }
    }
}

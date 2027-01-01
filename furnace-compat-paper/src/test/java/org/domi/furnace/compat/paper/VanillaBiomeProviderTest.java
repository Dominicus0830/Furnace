package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.Bukkit;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** Paper World#vanillaBiomeProvider: 바닐라 바이옴 원천이 월드의 청크에 담긴 바이옴과 같다. */
class VanillaBiomeProviderTest {

    @Test
    void matchesTheBiomesStoredInTheWorld() {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            var at = new BlockPos(8, 64, 8);
            server.loadChunk(0, 0);
            server.onRegion(at, () -> {
                var world = Compat.world(server.overworld());
                var provider = world.vanillaBiomeProvider();
                for (int y = -32; y <= 128; y += 32) assertEquals(world.getBiome(8, y, 8), provider.getBiome(world, 8, y, 8), "y=" + y);
                assertTrue(provider.getBiomes(world).contains(world.getBiome(8, 64, 8)));
                return null;
            });
        }
    }
}

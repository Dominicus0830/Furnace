package org.domi.furnace.compat.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** World#createExplosion — 블록 부수기 여부와 취소 결과가 Paper CraftWorld 와 같다. */
class WorldExplosionTest {

    @Test
    void breakBlocksFlagAndReturnValue() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            server.join("Dana");
            server.tick(2);
            var w = Bukkit.getWorlds().get(0);
            var pos = new BlockPos(5, 64, 5);
            server.execute("setblock 5 64 5 minecraft:stone");
            server.tick(2);
            var at = new Location(w, 5.5, 64.5, 5.5);
            // 블록을 안 부수면 그대로
            assertTrue(server.onRegion(pos, () -> w.createExplosion(at, 2f, false, false)));
            assertEquals(Material.STONE, server.onRegion(pos, () -> w.getBlockAt(5, 64, 5).getType()));
            // 부수면 사라진다(원인 없음 = STANDARD)
            assertTrue(server.onRegion(pos, () -> w.createExplosion(at, 4f, false, true)));
            assertFalse(server.onRegion(pos, () -> w.getBlockAt(5, 64, 5).getType()) == Material.STONE);
        }
    }
}

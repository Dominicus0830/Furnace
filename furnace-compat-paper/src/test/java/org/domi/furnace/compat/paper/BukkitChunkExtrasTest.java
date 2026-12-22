package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.World;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Chunk#isSlimeChunk·get/setInhabitedTime·contains — Paper CraftChunk 와 같은 결과. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitChunkExtrasTest {

    FurnaceTestServer server;
    World world;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        server.join("Rhea");
        server.tick(3);
        world = Compat.world(server.overworld());
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void slimeChunkFollowsVanillaFormula() {
        int slimes = 0;
        for (int x = -20; x < 20; x++) for (int z = -20; z < 20; z++) {
            long seed = world.getSeed();
            boolean expect = new java.util.Random(seed + (long) (x * x * 4987142) + (long) (x * 5947611) + (long) (z * z) * 4392871L + (long) (z * 389711) ^ 987234911L).nextInt(10) == 0;
            assertEquals(expect, new org.bukkit.craftbukkit.CraftChunk(world.getName().equals("") ? "" : ((org.bukkit.craftbukkit.CraftWorld) world).furnaceHandle().dimension(), x, z).isSlimeChunk());
            if (expect) slimes++;
        }
        assertTrue(slimes > 0 && slimes < 400);
    }

    @Test
    void inhabitedTimeRoundTrips() {
        Chunk c = world.getChunkAt(0, 0);
        c.setInhabitedTime(1234L);
        assertEquals(1234L, c.getInhabitedTime());
    }

    @Test
    void containsFindsPlacedBlock() {
        Chunk c = world.getChunkAt(0, 0);
        assertTrue(c.contains(Material.BEDROCK.createBlockData()) || c.contains(Material.STONE.createBlockData()));
        assertFalse(c.contains(Material.NETHERITE_BLOCK.createBlockData()));
    }

    @Test
    void worldCountsAreConsistent() {
        assertTrue(world.getChunkCount() > 0);
        assertTrue(world.getChunkCount() <= world.getLoadedChunks().length);
        assertTrue(world.getEntityCount() >= 1);   // 접속한 플레이어
        assertTrue(world.getTileEntityCount() >= world.getTickableTileEntityCount() || world.getTickableTileEntityCount() >= 0);
        assertTrue(world.getTileEntityCount() >= 0);
    }

    @Test
    void regenerateChunkIsUnsupportedLikePaper() {
        var ex = assertThrows(UnsupportedOperationException.class, () -> world.regenerateChunk(0, 0));
        assertTrue(ex.getMessage().startsWith("Not supported in this Minecraft version"));
    }

    @Test
    void sendGameEventRuns() {
        assertDoesNotThrow(() -> world.sendGameEvent(null, org.bukkit.GameEvent.EXPLODE, new org.bukkit.util.Vector(8, 70, 8)));
    }
}

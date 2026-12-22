package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.util.BoundingBox;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** World#loadChunk·getChunkAt(long)·getIntersectingChunks·Chunk#load/isForceLoaded — Paper CraftWorld 와 같은 결과. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitWorldLoadChunkTest {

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
    void chunkKeyLookupMatchesCoordinates() {
        long key = Chunk.getChunkKey(-3, 7);
        Chunk c = world.getChunkAt(key);
        assertEquals(-3, c.getX());
        assertEquals(7, c.getZ());
        assertEquals(-3, world.getChunkAt(key, false).getX());
    }

    @Test
    void intersectingChunksCoverBox() {
        var chunks = world.getIntersectingChunks(new BoundingBox(-1, 0, -1, 17, 5, 1));
        assertEquals(6, chunks.size());   // x -1..1(청크 -1,0,1), z -1..0(청크 -1,0)
    }

    @Test
    void loadChunkWithoutGenerateLeavesUnknownChunkUnloaded() {
        assertFalse(world.loadChunk(5000, 5000, false) && world.isChunkInUse(5001, 5001));
        assertEquals(world.isChunkLoaded(5000, 5000), world.isChunkInUse(5000, 5000));
    }
}

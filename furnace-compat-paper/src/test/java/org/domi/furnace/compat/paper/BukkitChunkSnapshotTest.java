package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.bukkit.ChunkSnapshot;
import org.bukkit.Material;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** Chunk#getChunkSnapshot: 만든 때의 블록·빛·높이를 읽고, 만든 뒤 바뀐 블록은 사본에 안 보인다. 요청 안 한 값은 Paper 문구의 IllegalStateException. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitChunkSnapshotTest {

    FurnaceTestServer server;
    String dim = "minecraft:overworld";
    BlockPos pos = new BlockPos(5, -20, 5);

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        server.tick(3);
        server.loadChunk(pos.chunkX(), pos.chunkZ());
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void snapshotKeepsTheValuesAtCaptureTime() {
        var chunk = Compat.block(dim, pos).getChunk();
        ChunkSnapshot snap = server.onRegion(pos, () -> {
            server.api().world(dim).block(pos).set(BlockData.of("stone"));
            var s = chunk.getChunkSnapshot(true, true, true, true);
            server.api().world(dim).block(pos).set(BlockData.AIR);
            return s;
        });
        assertEquals(Material.STONE, snap.getBlockType(5, -20, 5));
        assertEquals("minecraft:stone", snap.getBlockData(5, -20, 5).getAsString());
        assertTrue(snap.contains(Material.STONE.createBlockData()));
        assertTrue(snap.getHighestBlockYAt(5, 5) >= -20);
        assertEquals(Material.AIR, snap.getBlockType(5, 100, 5));
        assertEquals(0, snap.getX());
        assertEquals(0, snap.getZ());
        assertNotNull(snap.getBiome(5, 5));
        assertTrue(snap.getBlockSkyLight(5, 100, 5) >= 0);
        assertFalse(snap.isSectionEmpty((-20 + 64) >> 4));
        assertEquals("y out of range (expected -64-319, got 400)", assertThrows(IllegalArgumentException.class, () -> snap.getBlockType(1, 400, 1)).getMessage());
    }

    @Test
    void notRequestedValuesRefuseLikePaper() {
        var chunk = Compat.block(dim, pos).getChunk();
        ChunkSnapshot snap = server.onRegion(pos, () -> chunk.getChunkSnapshot(false, false, false, false));
        assertThrows(IllegalStateException.class, () -> snap.getHighestBlockYAt(1, 1));
        assertThrows(IllegalStateException.class, () -> snap.getBiome(1, 1));
        assertEquals("ChunkSnapshot created without light data. Please call getSnapshot with includeLightData=true",
                assertThrows(IllegalStateException.class, () -> snap.getBlockSkyLight(1, 1, 1)).getMessage());
    }

    @Test
    void emptySnapshotIsAirWithFullSkyLight() {
        var world = Bukkit.getWorld("world") != null ? Bukkit.getWorlds().get(0) : Bukkit.getWorlds().get(0);
        ChunkSnapshot snap = world.getEmptyChunkSnapshot(900, -900, true, false);
        assertEquals(900, snap.getX());
        assertEquals(org.bukkit.Material.AIR, snap.getBlockType(3, 10, 3));
        assertEquals(15, snap.getBlockSkyLight(3, 10, 3));
        assertEquals(0, snap.getBlockEmittedLight(3, 10, 3));
        assertEquals(-65, snap.getHighestBlockYAt(3, 3));
        assertTrue(snap.isSectionEmpty(5));
        assertTrue(snap.getBiome(3, 10, 3) != null);
        assertThrows(IllegalStateException.class, () -> snap.getRawBiomeTemperature(3, 3));
        var noBiome = world.getEmptyChunkSnapshot(900, -900, false, false);
        assertThrows(IllegalStateException.class, () -> noBiome.getBiome(3, 3));
    }
}

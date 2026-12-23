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

    /** 사본의 모든 칸이 뜬 순간의 월드(칸마다 읽은 값)와 같다 — 블록·빛·바이옴·높이·빈 구역. 뜬 뒤 고쳐도 그대로다. */
    @Test
    void everyCellMatchesTheWorldAtCaptureTime() {
        var world = Bukkit.getWorlds().get(0);
        var chunk = Compat.block(dim, pos).getChunk();
        server.onRegion(pos, () -> {
            var r = new java.util.Random(5);
            String[] states = {"stone", "oak_stairs[facing=east]", "glowstone", "water", "cave_air", "chest", "air"};
            for (int i = 0; i < 600; i++) {
                world.getBlockAt(r.nextInt(16), -64 + r.nextInt(384), r.nextInt(16))
                        .setBlockData(Bukkit.createBlockData("minecraft:" + states[r.nextInt(states.length)]), false);   // 공기뿐인 구역의 cave_air 는 바닐라처럼 그대로 공기
            }
            world.setBiome(2, 70, 9, org.bukkit.block.Biome.DESERT);
            return null;
        });
        server.tick(5);
        server.onRegion(pos, () -> {
            int cells = 384 * 256, i = 0;
            String[] block = new String[cells];
            int[] sky = new int[cells], lit = new int[cells];
            var biome = new org.bukkit.block.Biome[cells];
            var seen = new java.util.HashSet<String>();
            for (int y = -64; y < 320; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++, i++) {
                var b = world.getBlockAt(x, y, z);
                seen.add(block[i] = b.getBlockData().getAsString());
                sky[i] = b.getLightFromSky();
                lit[i] = b.getLightFromBlocks();
                biome[i] = world.getBiome(x, y, z);
            }
            var cap = server.api().world(dim).chunkCaptureNow(0, 0, true).orElseThrow();
            var snap = chunk.getChunkSnapshot(true, true, false, true);
            int[] top = new int[256];
            for (int k = 0; k < 256; k++) top[k] = world.getHighestBlockYAt(k & 15, k >> 4, org.bukkit.HeightMap.WORLD_SURFACE);
            server.api().world(dim).block(pos).set(BlockData.of("diamond_block"));
            i = 0;
            for (int y = -64; y < 320; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++, i++) {
                String at = x + "," + y + "," + z;
                assertEquals(block[i], snap.getBlockData(x, y, z).getAsString(), at);
                assertEquals(block[i], CompatBlockData.of(cap.palette().get(cap.blocks()[i])).getAsString(), at);
                assertEquals(sky[i], snap.getBlockSkyLight(x, y, z), at);
                assertEquals(sky[i], cap.skyLight()[i], at);
                assertEquals(lit[i], snap.getBlockEmittedLight(x, y, z), at);
                assertEquals(lit[i], cap.blockLight()[i], at);
                assertEquals(biome[i], snap.getBiome(x, y, z), at);
            }
            for (int k = 0; k < 256; k++) {
                assertEquals(top[k], snap.getHighestBlockYAt(k & 15, k >> 4));
                assertEquals(top[k], cap.highest()[k]);
            }
            for (int s = 0; s < 24; s++) assertEquals(cap.sectionEmpty()[s], snap.isSectionEmpty(s));
            for (String s : seen) assertTrue(snap.contains(Bukkit.createBlockData(s)), s);
            assertFalse(snap.contains(Material.DIAMOND_BLOCK.createBlockData()), "뜬 뒤 놓은 블록");
            assertTrue(snap.contains(org.bukkit.block.Biome.DESERT));
            assertFalse(snap.contains(org.bukkit.block.Biome.NETHER_WASTES));
            return null;
        });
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

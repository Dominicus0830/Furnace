package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.FallingBlock;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** World#spawnFallingBlock — Paper CraftWorld: 칸을 바꾸지 않고 (x, y, z) 그대로 만든다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitWorldFallingBlockTest {

    FurnaceTestServer server;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        var tp = server.join("Rhea");
        server.tick(3);
        var loc = tp.player().location();
        origin = new BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()) + 40, (int) Math.floor(loc.z()));
        server.loadChunk(origin.chunkX(), origin.chunkZ());
        server.tick(2);
        world = Compat.world(server.overworld());
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void spawnsAtExactPosition() {
        Location at = new Location(world, origin.x() + 0.25, origin.y() + 0.5, origin.z() + 0.75);
        FallingBlock fb = server.onRegion(origin, () -> world.spawnFallingBlock(at, Material.SAND.createBlockData()));
        assertNotNull(fb);
        assertEquals(Material.SAND, server.onRegion(origin, fb::getMaterial));
        Location got = server.onRegion(origin, fb::getLocation);
        assertEquals(at.getX(), got.getX(), 1e-9);
        assertEquals(at.getY(), got.getY(), 1e-9);
        assertEquals(at.getZ(), got.getZ(), 1e-9);
        FallingBlock legacy = server.onRegion(origin, () -> world.spawnFallingBlock(at, Material.GRAVEL, (byte) 3));
        assertEquals(Material.GRAVEL, server.onRegion(origin, legacy::getMaterial));
    }

    @Test
    void rejectsBadArguments() {
        Location at = new Location(world, origin.x(), origin.y(), origin.z());
        assertThrows(IllegalArgumentException.class, () -> world.spawnFallingBlock(null, Material.SAND.createBlockData()));
        assertThrows(IllegalArgumentException.class, () -> world.spawnFallingBlock(at, (org.bukkit.block.data.BlockData) null));
        assertThrows(IllegalArgumentException.class, () -> world.spawnFallingBlock(at, Material.DIAMOND, (byte) 0));
    }

    @Test
    @SuppressWarnings("unchecked")
    void entitiesByClassVarargs() {
        Location at = new Location(world, origin.x() + 0.5, origin.y() + 2, origin.z() + 0.5);
        FallingBlock fb = server.onRegion(origin, () -> world.spawnFallingBlock(at, Material.SAND.createBlockData()));
        java.util.Collection<?> found = server.onRegion(origin, () -> world.getEntitiesByClass(new Class[] {FallingBlock.class, FallingBlock.class}));
        assertTrue(found.contains(fb));
    }

    /** 바닐라 setChunkForced 처럼 주 스레드에서는 돌아올 때 청크가 올라와 있다. */
    @Test
    void forceLoadOnPrimaryThreadLoadsAtOnce() {
        int cx = origin.chunkX() + 300, cz = origin.chunkZ();
        assertFalse(world.isChunkLoaded(cx, cz));
        assertTrue(server.onGlobal(() -> {
            try (var s = org.domi.furnace.compat.thread.PrimaryThread.enter()) {
                world.setChunkForceLoaded(cx, cz, true);
                return world.isChunkLoaded(cx, cz);
            }
        }));
        world.setChunkForceLoaded(cx, cz, false);
    }

    @Test
    void forceLoadAndExplosionOverloads() {
        int cx = origin.chunkX(), cz = origin.chunkZ();
        assertFalse(world.isChunkForceLoaded(cx, cz));
        world.setChunkForceLoaded(cx, cz, true);
        assertTrue(world.isChunkForceLoaded(cx, cz));
        assertTrue(world.getForceLoadedChunks().stream().anyMatch(c -> c.getX() == cx && c.getZ() == cz));
        world.setChunkForceLoaded(cx, cz, false);
        assertFalse(world.isChunkForceLoaded(cx, cz));
        assertTrue(world.getForceLoadedChunks().isEmpty());
        Location at = new Location(world, origin.x() + 0.5, origin.y() + 5, origin.z() + 0.5);
        assertTrue(server.onRegion(origin, () -> world.createExplosion(null, at, 0f, false, false)));
        assertTrue(server.onRegion(origin, () -> world.createExplosion(null, at, 0f)));
    }

    @Test
    void playNoteAndSeeingChunk() {
        Location at = new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5);
        server.onRegion(origin, () -> { world.playNote(at, org.bukkit.Instrument.PIANO, new org.bukkit.Note(5)); return null; });
        assertTrue(world.getPlayersSeeingChunk(1_000_000, 1_000_000).isEmpty());
    }
}

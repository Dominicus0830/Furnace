package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** World#getInfiniburn(차원 종류 태그의 블록)·ChunkUnloadEvent#setSaveChunk 가 API 이벤트로 되돌아가는지. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitWorldInfiniburnTest {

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
    void overworldInfiniburnIsTheVanillaTag() {
        var set = world.getInfiniburn();
        assertTrue(set instanceof java.util.HashSet);
        assertTrue(set.contains(Material.NETHERRACK));
        assertTrue(set.contains(Material.MAGMA_BLOCK));
        assertFalse(set.contains(Material.STONE));
        set.clear();   // Paper 도 복사본
        assertFalse(world.getInfiniburn().isEmpty());
    }

    @Test
    void saveChunkDefaultsTrueAndBridgesBack() {
        var chunk = new org.bukkit.craftbukkit.CraftChunk(((org.bukkit.craftbukkit.CraftWorld) world).furnaceHandle().dimension(), 5, 5);
        var plain = new org.bukkit.event.world.ChunkUnloadEvent(chunk);
        assertTrue(plain.isSaveChunk());
        plain.setSaveChunk(false);
        assertFalse(plain.isSaveChunk());
        var api = new org.domi.furnace.api.event.world.ChunkUnloadEvent("w", 1, 2);
        assertTrue(api.saveChunk());
        api.saveChunk(false);
        assertFalse(api.saveChunk());
    }

    @Test
    void blockStateDropsMatchBlockDrops() {
        var api = server.overworld();
        org.domi.furnace.compat.nms.NmsOwner.call(api, 3, 200, 3, "test", () -> {
            var b = world.getBlockAt(3, 200, 3);
            b.setType(Material.COBBLESTONE);
            var state = b.getState();
            assertEquals(b.getDrops(), state.getDrops());
            assertEquals(b.getDrops(null), state.getDrops(null));
            return null;
        });
    }
}

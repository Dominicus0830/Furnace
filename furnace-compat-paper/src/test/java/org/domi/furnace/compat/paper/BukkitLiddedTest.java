package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Material;
import org.bukkit.block.Lidded;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** Lidded: 놓이지 않은 상태는 Paper 처럼 open/close 가 IllegalStateException, isOpen 은 닫힘. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitLiddedTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        org.bukkit.Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        server.tick(3);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void unplacedStatesRefuseOpenAndClose() {
        for (Material m : new Material[] {Material.CHEST, Material.BARREL, Material.ENDER_CHEST, Material.SHULKER_BOX}) {
            var st = m.createBlockData().createBlockState();
            assertInstanceOf(Lidded.class, st, m.name());
            var lid = (Lidded) st;
            assertFalse(lid.isOpen());
            assertEquals("The blockState must be placed to call this method", assertThrows(IllegalStateException.class, lid::open).getMessage());
            assertThrows(IllegalStateException.class, lid::close);
        }
    }
}

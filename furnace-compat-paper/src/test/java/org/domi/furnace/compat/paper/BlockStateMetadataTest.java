package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.bukkit.block.BlockState;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** BlockState 도 Metadatable — 놓이지 않은 상태는 Paper 문구의 IllegalStateException. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BlockStateMetadataTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void unplacedStateRejectsMetadata() {
        BlockState s = Bukkit.createBlockData("minecraft:stone").createBlockState();
        assertTrue(s instanceof org.bukkit.metadata.Metadatable);
        var e = assertThrows(IllegalStateException.class, () -> s.hasMetadata("k"));
        assertEquals("The blockState must be placed to call this method", e.getMessage());
        assertThrows(IllegalStateException.class, () -> s.getMetadata("k"));
        assertThrows(IllegalStateException.class, () -> s.removeMetadata("k", null));
    }

    @Test
    void inventoryTypeDefaultTitleIsPlainText() {
        assertEquals(net.kyori.adventure.text.Component.text("Chest"), org.bukkit.event.inventory.InventoryType.CHEST.defaultTitle());
    }
}

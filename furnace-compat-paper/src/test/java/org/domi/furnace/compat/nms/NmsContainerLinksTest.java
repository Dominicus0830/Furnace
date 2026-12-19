package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertSame;

import net.minecraft.world.inventory.MenuType;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.event.inventory.InventoryType;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Paper {@code CraftContainer#getNotchInventoryType} 와 같은 표(2026-12-19). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsContainerLinksTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        server.tick(1);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void chestLikeInventoriesAreSizedByRows() {
        assertSame(MenuType.GENERIC_9x1, NmsContainerLinks.getNotchInventoryType(Bukkit.createInventory(null, 9)));
        assertSame(MenuType.GENERIC_9x3, NmsContainerLinks.getNotchInventoryType(Bukkit.createInventory(null, 27)));
        assertSame(MenuType.GENERIC_9x6, NmsContainerLinks.getNotchInventoryType(Bukkit.createInventory(null, 54)));
    }

    @Test
    void otherTypesFollowThePaperTable() {
        assertSame(MenuType.HOPPER, NmsContainerLinks.getNotchInventoryType(Bukkit.createInventory(null, InventoryType.HOPPER)));
        assertSame(MenuType.GENERIC_3x3, NmsContainerLinks.getNotchInventoryType(Bukkit.createInventory(null, InventoryType.DROPPER)));
    }
}

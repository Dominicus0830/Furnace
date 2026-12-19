package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** removeItem 은 보관 칸만, removeItemAnySlot 은 모든 칸(Paper CraftInventory). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitInventoryRemoveItemTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void removeItemOnlyStorageSlotsVersusAnySlot() {
        var inv = Bukkit.createInventory(null, InventoryType.HOPPER);
        inv.setItem(0, new ItemStack(Material.DIAMOND, 3));
        var left = inv.removeItem(new ItemStack(Material.DIAMOND, 5));
        assertEquals(2, left.get(0).getAmount());
        assertNull(inv.getItem(0));
        inv.setItem(1, new ItemStack(Material.GOLD_INGOT, 2));
        assertEquals(0, inv.removeItemAnySlot(new ItemStack(Material.GOLD_INGOT, 2)).size());
        assertNull(inv.getItem(1));
    }
}

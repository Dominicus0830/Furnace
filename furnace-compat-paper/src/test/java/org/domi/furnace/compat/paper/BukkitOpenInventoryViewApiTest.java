package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.Test;

/** Paper HumanEntity#openInventory(InventoryView): 만든 창을 다시 연다. */
class BukkitOpenInventoryViewApiTest {

    @Test
    void reopensAViewAndRejectsAnotherPlayersView() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            TestPlayer a = server.join("Rhea");
            TestPlayer b = server.join("Sol");
            server.tick(2);
            Player pa = Compat.player(a.player());
            Player pb = Compat.player(b.player());
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            Inventory inv = Bukkit.createInventory(null, 27, "Box");
            InventoryView view = pa.openInventory(inv);
            server.tick(2);
            pa.closeInventory();
            server.tick(2);
            pa.openInventory(view);
            server.tick(2);
            assertSame(inv, pa.getOpenInventory().getTopInventory());
            assertEquals("Box", pa.getOpenInventory().getTitle());
            assertThrows(IllegalArgumentException.class, () -> pb.openInventory(view), "남의 창은 못 연다");
        }
    }
}

package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.lang.ref.WeakReference;
import org.bukkit.craftbukkit.inventory.CraftInventoryCustom;
import org.bukkit.event.inventory.InventoryType;
import org.junit.jupiter.api.Test;

class CustomInventoryKeepTest {

    /** 창(메뉴)이 살아 있으면, 플러그인이 안 쥐어도 같은 Bukkit 인벤토리가 남는다. */
    @Test
    void menuKeepsItsBukkitInventory() throws Exception {
        CraftInventoryCustom inventory = CraftInventoryCustom.ofType(null, InventoryType.CHEST, "t");
        var menu = inventory.menu();
        var weak = new WeakReference<>(inventory);
        inventory = null;
        for (int i = 0; i < 20; i++) {
            System.gc();
            Thread.sleep(5);
        }
        assertNotNull(weak.get());
        assertNotNull(CraftInventoryCustom.of(menu));
    }
}

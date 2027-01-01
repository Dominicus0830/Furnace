package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Bukkit 목록에 없는 아이템: Paper 처럼 AIR 로 읽히되, 읽기·복사·도로 넣기로는 원래 값이 바뀌거나 사라지지 않는다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class UnlistedItemTest {

    private final ItemStack odd = new ItemStack("test:odd_thing", 3);
    private FurnaceTestServer server;

    @BeforeAll
    void start() throws Exception {
        server = FurnaceTestServer.builder().start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void readsAsAirButKeepsTheRealItem() {
        var item = CompatItems.copyOf(odd);
        assertEquals(Material.AIR, item.getType());
        assertFalse(item.isEmpty());
        assertEquals(odd, CompatItems.toFurnace(item));

        item.getItemMeta();
        item.getEnchantments();
        item.setType(item.getType());   // Paper: 지금 종류와 같으면 아무 일도 없다
        assertEquals(odd, CompatItems.toFurnace(item));
        assertEquals(odd, CompatItems.toFurnace(item.clone()));
        assertEquals(odd, CompatItems.toFurnace(new org.bukkit.inventory.ItemStack(item)));
        assertTrue(item.isSimilar(item.clone()));
        assertEquals(3, item.getMaxStackSize(), "실제 한도를 몰라 더 합치지 않는다");
    }

    @Test
    void pluginInventoryGetAndSetKeepTheRealItem() {
        var box = Bukkit.createInventory(null, 9);
        box.setItem(0, CompatItems.copyOf(odd));
        var read = box.getItem(0);
        assertEquals(Material.AIR, read.getType());
        box.setItem(1, read);
        box.setItem(0, box.getItem(0));
        box.addItem(CompatItems.copyOf(odd));
        int total = 0;
        for (var i : box.getContents()) if (i != null) {
            assertEquals("test:odd_thing", CompatItems.toFurnace(i).type());
            total += i.getAmount();
        }
        assertEquals(9, total, "3개씩 세 칸, 합쳐지거나 사라지지 않는다");
    }
}

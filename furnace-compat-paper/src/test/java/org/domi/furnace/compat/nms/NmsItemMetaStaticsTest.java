package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Paper {@code CraftItemStack.getItemMeta(NMS)}·{@code setItemMeta(NMS, meta)} 정적 다리(2026-12-19). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsItemMetaStaticsTest {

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
    void metaRoundTripsThroughTheNmsStackInPlace() {
        ItemStack nms = new ItemStack(Items.APPLE, 3);
        ItemMeta meta = CraftItemStack.getItemMeta(nms);
        meta.setDisplayName("Shiny");
        assertTrue(CraftItemStack.setItemMeta(nms, meta));
        assertEquals("Shiny", CraftItemStack.asBukkitCopy(nms).getItemMeta().getDisplayName(), "NMS 스택이 제자리에서 바뀐다");
        assertEquals(3, nms.getCount());
        assertEquals(Items.APPLE, nms.getItem());
    }

    @Test
    void emptyStacksHaveNoMeta() {
        assertNull(CraftItemStack.getItemMeta(ItemStack.EMPTY));
        // 빈 메타는 어느 스택에나 "태그 없음"으로 들어간다(Paper 1.20.1)
        assertTrue(CraftItemStack.setItemMeta(ItemStack.EMPTY, CraftItemStack.getItemMeta(new ItemStack(Items.APPLE))));
        assertEquals(Material.AIR, CraftItemStack.asBukkitCopy(ItemStack.EMPTY).getType());
    }
}

package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** HumanEntity#getEnderChest: 서버 엔더 상자 27칸의 살아 있는 보기(읽기·쓰기가 서버 칸에 닿는다). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitEnderChestTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        server.tick(3);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void enderChestIsLive() {
        var tp = server.join("Dana");
        org.bukkit.entity.Player p = Compat.player(tp.player());
        var ec = p.getEnderChest();
        assertEquals(27, ec.getSize());
        assertEquals(InventoryType.ENDER_CHEST, ec.getType());
        ec.setItem(5, new ItemStack(Material.DIAMOND, 3));
        assertEquals(new ItemStack(Material.DIAMOND, 3), p.getEnderChest().getItem(5));
        assertSame(ec, p.getEnderChest());
        ec.clear();
        assertNull(ec.getItem(5) == null || ec.getItem(5).getType() == Material.AIR ? null : ec.getItem(5));
    }

    @Test
    void openInventoryShowsAnotherPlayersEnderChest() {
        var a = server.join("Rhea");
        var b = server.join("Sol");
        org.bukkit.entity.Player viewer = Compat.player(a.player());
        org.bukkit.entity.Player owner = Compat.player(b.player());
        owner.getEnderChest().setItem(2, new ItemStack(Material.EMERALD, 4));
        var view = viewer.openInventory(owner.getEnderChest());
        assertEquals(InventoryType.ENDER_CHEST, view.getTopInventory().getType());
        server.tick(5);
        a.sync();
        var open = viewer.getOpenInventory().getTopInventory();
        assertEquals(InventoryType.ENDER_CHEST, open.getType());
        assertEquals(owner, open.getHolder());
        assertEquals(new ItemStack(Material.EMERALD, 4), open.getItem(2));
    }
}

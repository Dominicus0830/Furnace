package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import net.minecraft.core.BlockPos;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.inventory.CraftBlockInventoryHolder;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Paper CraftBlockInventoryHolder(LevelAccessor, BlockPos, Container): 블록 칸과, NMS 컨테이너 칸을 그대로 읽고 쓰는 인벤토리. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsBlockInventoryHolderTest {

    FurnaceTestServer server;
    net.minecraft.server.level.ServerLevel level;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.start();
        Bukkit.setServer(CraftServer.INSTANCE);
        var tp = server.join("Holder");
        server.tick(3);
        level = ((CraftWorld) ((CraftPlayer) Compat.player(tp.player())).getWorld()).getHandle();
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void inventoryReadsAndWritesTheContainer() {
        var container = new NmsLocalContainer(9);
        container.setItem(2, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 5));
        var holder = new CraftBlockInventoryHolder(level, new BlockPos(3, 70, 4), container);
        assertEquals(3, holder.getBlock().getX());
        assertEquals(70, holder.getBlock().getY());
        var inv = holder.getInventory();
        assertEquals(9, inv.getSize());
        assertEquals(Material.DIAMOND, inv.getItem(2).getType());
        assertEquals(5, inv.getItem(2).getAmount());
        inv.setItem(4, new org.bukkit.inventory.ItemStack(Material.GOLD_INGOT, 7));
        assertEquals(7, container.getItem(4).getCount());
        assertSame(net.minecraft.world.item.Items.GOLD_INGOT, container.getItem(4).getItem());
    }
}

package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.bukkit.Material;
import org.bukkit.craftbukkit.inventory.CraftInventory;
import org.bukkit.event.inventory.InventoryType;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** NMS 컨테이너 ↔ Bukkit 인벤토리 감싸기와 인벤토리 창의 제작 칸. */
class NmsContainerWrapTest {

    private static FurnaceTestServer server;

    private static final java.util.List<String> PREPARED = new java.util.concurrent.CopyOnWriteArrayList<>();

    @BeforeAll
    static void start() throws Exception {
        var jar = org.domi.furnace.compat.paper.fixtures.Jars.bukkit(java.nio.file.Files.createTempDirectory("wrap").resolve("order.jar"), "plugin.yml", """
                name: Order
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.OrderPlugin
                api-version: '1.20'
                """, org.domi.furnace.compat.paper.fixtures.OrderPlugin.class);
        server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start();
        org.bukkit.Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        // 시험 서버에는 바닐라 레시피 데이터가 없다 — 결과 칸은 재계산 때 뜨는 PrepareItemCraftEvent 가 채운다(격자에 참나무 원목이 있을 때만).
        org.bukkit.Bukkit.getPluginManager().registerEvents(new org.bukkit.event.Listener() {
            @org.bukkit.event.EventHandler
            public void on(org.bukkit.event.inventory.PrepareItemCraftEvent e) {
                var first = e.getInventory().getMatrix()[0];
                PREPARED.add(first == null ? "-" : first.getType().name());
                if (first != null && first.getType() == Material.OAK_LOG) e.getInventory().setResult(new org.bukkit.inventory.ItemStack(Material.OAK_PLANKS, 4));
            }
        }, org.bukkit.Bukkit.getPluginManager().getPlugin("Order"));
    }

    @AfterAll
    static void stop() { server.close(); }

    @Test
    void containerWrappedAsInventoryReadsAndWritesTheSameContainer() {
        Container c = new NmsLocalContainer(9, null);
        CraftInventory inv = new CraftInventory(c);
        assertEquals(InventoryType.CHEST, inv.getType());
        assertEquals(9, inv.getSize());
        assertSame(c, inv.getInventory());
        inv.setItem(3, new org.bukkit.inventory.ItemStack(Material.STONE, 5));
        assertEquals(5, c.getItem(3).getCount());
        assertSame(Items.STONE, c.getItem(3).getItem());
        c.setItem(0, new ItemStack(Items.DIRT, 2));
        assertEquals(Material.DIRT, inv.getItem(0).getType());
        inv.getItem(3).setAmount(1);
        assertEquals(1, c.getItem(3).getCount());
    }

    @Test
    void craftingGridOfInventoryMenuIsLiveAndUpdatesTheResult() {
        var tp = server.join("GridProbe");
        server.tick(3);
        server.awaitPlayersTicking();   // region 에서 한 번 틱돌기 전에는 창 다시 셈하기가 다음 틱으로 밀린다
        ServerPlayer p = ((org.bukkit.craftbukkit.entity.CraftPlayer) Compat.player(tp.player())).getHandle();
        InventoryMenu menu = (InventoryMenu) org.domi.furnace.compat.nms.gen.FieldRedirects.get$Player$inventoryMenu(p);
        var grid = menu.getCraftSlots();
        assertSame(grid, menu.getCraftSlots());
        assertEquals(4, grid.getContainerSize());
        Container result = new NmsLocalContainer(1, null);
        var wrapped = new org.bukkit.craftbukkit.inventory.CraftInventoryCrafting(grid, result);   // Paper: getInventory 는 격자, 칸 0 은 결과
        assertSame(grid, wrapped.getInventory());
        result.setItem(0, new ItemStack(Items.STONE, 3));
        assertEquals(3, wrapped.getResult().getAmount());
        assertEquals(5, wrapped.getSize());
        server.onRegion(at(p), () -> {
            grid.setItem(0, new ItemStack(Items.OAK_LOG, 1));   // 바닐라 격자는 넣으면 창이 다시 셈한다
            return null;
        });
        server.tick(2);
        assertSame(Items.OAK_LOG, grid.getItem(0).getItem());
        assertSame(Items.OAK_PLANKS, menu.getSlot(InventoryMenu.RESULT_SLOT).getItem().getItem());
        int before = PREPARED.size();
        server.onRegion(at(p), () -> { menu.slotsChanged(grid); return null; });
        assertEquals(before + 1, PREPARED.size(), "slotsChanged 는 결과를 다시 셈한다");
        server.onRegion(at(p), () -> grid.removeItem(0, 1));
        server.tick(2);
        assertEquals(true, menu.getSlot(InventoryMenu.RESULT_SLOT).getItem().isEmpty());
    }

    private static org.domi.furnace.api.world.BlockPos at(ServerPlayer p) {
        var l = p.getBukkitEntity().getLocation();
        return new org.domi.furnace.api.world.BlockPos(l.getBlockX(), l.getBlockY(), l.getBlockZ());
    }
}

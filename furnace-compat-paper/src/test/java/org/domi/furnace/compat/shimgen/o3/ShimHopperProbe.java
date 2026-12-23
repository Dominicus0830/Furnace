package org.domi.furnace.compat.shimgen.o3;

import static org.domi.furnace.compat.shimgen.o3.ShimBlockEntityStateProbe.call;
import static org.domi.furnace.compat.shimgen.o3.ShimBlockEntityStateProbe.check;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.domi.furnace.test.FurnaceTestServer;

/** 깔때기 몸통(2026-12-23): 플러그인이 NMS 로 부른 옮기기가 월드의 칸에 닿고 이동 이벤트를 부르는가. */
public final class ShimHopperProbe {
    private ShimHopperProbe() {}

    public static List<String> run() throws Exception {
        var jar = org.domi.furnace.compat.paper.fixtures.Jars.bukkit(java.nio.file.Files.createTempDirectory("hopper").resolve("order.jar"), "plugin.yml", """
                name: Order
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.OrderPlugin
                api-version: '1.21'
                """, org.domi.furnace.compat.paper.fixtures.OrderPlugin.class);
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            World w = Bukkit.getWorlds().get(0);
            server.loadChunk(0, 0);
            server.onRegion(new org.domi.furnace.api.world.BlockPos(3, 120, 3), () -> {
                ShimBlockEntityStateProbe.part(out, "hopper", () -> hopper(out, w));
                return null;
            });
            server.tick(1);
        } finally {
            server.close();
        }
        return out;
    }

    private static Container at(World w, int x, int y, Material m) {
        w.getBlockAt(x, y, 3).setType(Material.AIR);
        w.getBlockAt(x, y, 3).setType(m);
        ServerLevel level = ((CraftWorld) w).getHandle();
        return (Container) level.getBlockEntity(new BlockPos(x, y, 3));
    }

    private static int count(Container c, int slot) { return c.getItem(slot).isEmpty() ? 0 : c.getItem(slot).getCount(); }

    private static Class<?> hoppers() throws Exception { return Class.forName("net.minecraft.world.level.block.entity.HopperBlockEntity", true, ShimHopperProbe.class.getClassLoader()); }

    private static Object add(Container to, ItemStack stack, Direction face) throws Exception { return call(hoppers(), "addItem", null, to, stack, face); }

    private static void hopper(List<String> out, World w) throws Exception {
        ServerLevel level = ((CraftWorld) w).getHandle();
        Container hopper = at(w, 3, 120, Material.HOPPER);

        ItemStack rest = (ItemStack) add(hopper, new ItemStack(Items.APPLE, 10), null);
        check(out, "added to empty slot", 10, count(hopper, 0));
        check(out, "nothing left", true, rest.isEmpty());
        add(hopper, new ItemStack(Items.APPLE, 60), Direction.UP);
        check(out, "merged to the max", 64, count(hopper, 0));
        check(out, "overflow in next slot", 6, count(hopper, 1));

        SimpleContainer mine = new SimpleContainer(1);
        add(mine, new ItemStack(Items.STONE, 3), null);
        check(out, "plugin container", 3, count(mine, 0));

        List<InventoryMoveItemEvent> seen = new ArrayList<>();
        boolean[] cancel = {false};
        var listener = new org.bukkit.event.Listener() {};
        Bukkit.getPluginManager().registerEvent(InventoryMoveItemEvent.class, listener, org.bukkit.event.EventPriority.NORMAL, (l, e) -> {
            InventoryMoveItemEvent m = (InventoryMoveItemEvent) e;
            seen.add(m);
            m.setCancelled(cancel[0]);
        }, Bukkit.getPluginManager().getPlugin("Order"));
        try {
            Container chest = at(w, 3, 121, Material.CHEST);
            chest.setItem(0, new ItemStack(Items.STONE, 5));
            hopper.clearContent();

            cancel[0] = true;
            check(out, "cancelled pull answers true like Paper", true, call(hoppers(), "suckInItems", level, hopper));
            check(out, "cancelled keeps source", 5, count(chest, 0));
            check(out, "cancelled keeps hopper", 0, count(hopper, 0));

            cancel[0] = false;
            seen.clear();
            check(out, "pull", true, call(hoppers(), "suckInItems", level, hopper));
            check(out, "source after pull", 4, count(chest, 0));
            check(out, "hopper after pull", 1, count(hopper, 0));
            check(out, "one event", 1, seen.size());
            if (!seen.isEmpty()) {
                check(out, "event source", 27, seen.get(0).getSource().getSize());
                check(out, "event destination", 5, seen.get(0).getDestination().getSize());
                check(out, "initiator", 5, seen.get(0).getInitiator().getSize());
            }

            // 큰 상자: 이벤트의 출처가 54칸
            at(w, 3, 121, Material.CHEST);
            var right = (org.bukkit.block.data.type.Chest) Material.CHEST.createBlockData();
            right.setType(org.bukkit.block.data.type.Chest.Type.RIGHT);
            var left = (org.bukkit.block.data.type.Chest) Material.CHEST.createBlockData();
            left.setType(org.bukkit.block.data.type.Chest.Type.LEFT);
            w.getBlockAt(3, 121, 3).setBlockData(left, false);
            w.getBlockAt(4, 121, 3).setBlockData(right, false);
            ((Container) level.getBlockEntity(new BlockPos(3, 121, 3))).setItem(0, new ItemStack(Items.STONE, 2));
            seen.clear();
            check(out, "pull from double chest", true, call(hoppers(), "suckInItems", level, hopper));
            check(out, "double chest source", 54, seen.isEmpty() ? -1 : seen.get(0).getSource().getSize());

            // 내보내기: 아래를 보는 깔때기 → 아래 상자
            Container below = at(w, 3, 119, Material.CHEST);
            w.getBlockAt(3, 121, 3).setType(Material.AIR);
            w.getBlockAt(4, 121, 3).setType(Material.AIR);
            hopper.clearContent();
            hopper.setItem(0, new ItemStack(Items.APPLE, 3));
            call(hopper, "setCooldown", 0);
            seen.clear();
            call(hoppers(), "pushItemsTick", level, new BlockPos(3, 120, 3), level.getBlockState(new BlockPos(3, 120, 3)), hopper);
            check(out, "pushed one", 1, count(below, 0));
            check(out, "left in hopper", 2, count(hopper, 0));
            check(out, "push event", 1, seen.size());
        } finally {
            org.bukkit.event.HandlerList.unregisterAll(listener);
        }
    }
}

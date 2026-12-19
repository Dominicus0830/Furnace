package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.PlayerEnderChestContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;

/**
 * 플레이어 엔더 상자 칸(2026-12-19) — 전체 껍데기 쪽. {@link EnderChestShellTest} 가 전체 껍데기 로더에 올려 부른다.
 * NMS {@code Player#getEnderChestInventory()} 가 서버(그리고 Bukkit {@code getEnderChest()})와 같은 27칸을 양쪽으로 비추는지 본다.
 */
public final class ShimEnderChestProbe {
    private ShimEnderChestProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    public static List<String> run() throws Exception {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            TestPlayer t = server.join("EnderNms");
            server.tick(3);
            CraftPlayer p = (CraftPlayer) Bukkit.getPlayer(t.uuid());
            ServerPlayer sp = p.getHandle();

            PlayerEnderChestContainer ec = sp.getEnderChestInventory();
            check(out, "same object", true, ec == sp.getEnderChestInventory());
            check(out, "size", 27, ec.getContainerSize());
            check(out, "empty", true, ec.isEmpty());

            // Bukkit·서버가 넣은 것이 NMS 칸에 보인다
            p.getEnderChest().setItem(3, new org.bukkit.inventory.ItemStack(Material.DIAMOND, 5));
            check(out, "sees bukkit write", Items.DIAMOND, ec.getItem(3).getItem());
            check(out, "sees count", 5, ec.getItem(3).getCount());
            check(out, "not empty", false, ec.isEmpty());

            // NMS 로 넣은 것이 서버·Bukkit 에 보인다
            ec.setItem(7, new ItemStack(Items.APPLE, 2));
            check(out, "bukkit sees nms write", new org.bukkit.inventory.ItemStack(Material.APPLE, 2), p.getEnderChest().getItem(7));
            // 돌려받은 스택을 고치면 칸이 바뀐다(묶인 스택)
            ec.getItem(7).shrink(1);
            check(out, "shrink writes through", 1, p.getEnderChest().getItem(7).getAmount());
            // addItem·removeItem
            ItemStack left = ec.addItem(new ItemStack(Items.DIAMOND, 4));
            check(out, "addItem merges", true, left.isEmpty());
            check(out, "diamond total", 9, p.getEnderChest().getItem(3).getAmount());
            ItemStack taken = ec.removeItem(3, 9);
            check(out, "removeItem", 9, taken.getCount());
            check(out, "bukkit slot cleared", true, p.getEnderChest().getItem(3) == null || p.getEnderChest().getItem(3).getType() == Material.AIR);
            ec.clearContent();
            check(out, "clear", true, p.getEnderChest().getItem(7) == null || p.getEnderChest().getItem(7).getType() == Material.AIR);
            server.tick(2);
            t.close();
        } finally {
            server.close();
        }
        return out;
    }
}

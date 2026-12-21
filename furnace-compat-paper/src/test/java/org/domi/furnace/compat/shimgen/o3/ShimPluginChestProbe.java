package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;

/**
 * 플러그인이 만든 바닐라 창(docs/compat/plugin-built-menus-2026-12-21.md) — 전체 껍데기 쪽. {@link PluginChestShellTest} 가 전체 껍데기 로더에 올려 부른다.
 * 1) 서버가 연 상자 창의 보기는 지금처럼 손 상위(서버 창)로 돈다 — Paper 필드를 쓰는 몸통은 가드가 막거나 상위로 넘긴다.
 * 2) 플러그인이 {@code new ChestMenu(...)} 로 만든 창은 Paper 생성자·stillValid·quickMoveStack·removed 몸통으로 돈다(서버 창에 붙인 뒤에도).
 */
public final class ShimPluginChestProbe {
    private ShimPluginChestProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!java.util.Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    public static List<String> run() throws Exception {
        List<String> out = new ArrayList<>();
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            TestPlayer t0 = server.join("ChestMenu");
            server.tick(3);
            TestPlayer t = t0;
            CraftPlayer p = (CraftPlayer) Bukkit.getPlayer(t.uuid());
            ServerPlayer sp = p.getHandle();

            // 1) 서버가 연 창의 보기
            p.openInventory(Bukkit.createInventory(null, 27));
            server.tick(2);
            AbstractContainerMenu view = FieldRedirects.get$Player$containerMenu(sp);
            check(out, "view class", ChestMenu.class, view.getClass());
            check(out, "view stillValid goes to the server window", true, view.stillValid(sp));
            try {
                ChestMenu.class.getMethod("getContainer").invoke(view);
                out.add("view getContainer: expected the shell throw (Paper field is empty on a server window view)");
            } catch (java.lang.reflect.InvocationTargetException expected) {
                // 껍데기 던지기 그대로
            }
            p.closeInventory();
            server.tick(2);

            t.close();
            server.tick(2);
            // 2) 플러그인이 만든 상자 창(9칸 상자 + 플레이어 36칸) — 새 플레이어로
            t = server.join("ChestMenu2");
            server.tick(3);
            p = (CraftPlayer) Bukkit.getPlayer(t.uuid());
            sp = p.getHandle();
            ShimPluginDrivenProbe.Box box = new ShimPluginDrivenProbe.Box();
            box.items[0] = new ItemStack(Items.DIRT, 5);
            int id = sp.nextContainerCounter();
            // Paper 공개 생성자(가벼운 컴파일 세계에는 생성기 전용 생성자만 보인다)
            ChestMenu menu = ChestMenu.class.getConstructor(MenuType.class, int.class, net.minecraft.world.entity.player.Inventory.class,
                    net.minecraft.world.Container.class, int.class).newInstance(MenuType.GENERIC_9x1, id, sp.getInventory(), box, 1);
            check(out, "plugin slots", 45, menu.slots.size());
            check(out, "plugin container", true, ChestMenu.class.getMethod("getContainer").invoke(menu) == box);
            check(out, "plugin not a view", false, menu.furnaceServerView());
            check(out, "plugin stillValid (Paper body)", true, menu.stillValid(sp));
            FieldRedirects.set$Player$containerMenu(sp, menu);
            sp.initMenu(menu);
            check(out, "open", true, FieldRedirects.get$Player$containerMenu(sp) == menu);
            check(out, "top size", 9, p.getOpenInventory().getTopInventory().getSize());
            int state = menu.getStateId();
            t.sendPacket(0x0E, b -> {
                Types.writeVarInt(b, id); Types.writeVarInt(b, state); b.writeShort(0); b.writeByte(0);
                Types.writeVarInt(b, 1); Types.writeVarInt(b, 0); Types.writeVarInt(b, 0);
            });
            server.tick(2);
            check(out, "shift click moved out of box (Paper quickMoveStack)", true, box.items[0].isEmpty());
            check(out, "shift click moved into inventory", true, p.getInventory().contains(Material.DIRT, 5));
            t.sendPacket(0x0F, b -> Types.writeVarInt(b, id));
            server.tick(2);
            check(out, "closed", true, FieldRedirects.get$Player$containerMenu(sp) == FieldRedirects.get$Player$inventoryMenu(sp));
            t.close();
        } finally {
            server.close();
        }
        return out;
    }
}

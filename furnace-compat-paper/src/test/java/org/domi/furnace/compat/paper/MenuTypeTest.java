package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.MenuType;
import org.bukkit.inventory.view.AnvilView;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** Paper MenuType: 25개 상수·레지스트리·typed·일반 창 만들기(전용 보기가 필요한 종류는 create 만 UnsupportedFeature). */
class MenuTypeTest {

    @Test
    void constantsRegistryAndViews() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start()) {
            Bukkit.setServer(CraftServer.INSTANCE);
            assertEquals(25, Registry.MENU.stream().count());
            assertSame(MenuType.GENERIC_9X3, Registry.MENU.get(NamespacedKey.minecraft("generic_9x3")));
            assertEquals(NamespacedKey.minecraft("anvil"), MenuType.ANVIL.getKey());
            assertEquals(AnvilView.class, MenuType.ANVIL.getInventoryViewClass());
            assertEquals(java.util.Set.of(org.bukkit.FeatureFlag.VANILLA), MenuType.HOPPER.requiredFeatures());
            assertSame(MenuType.ANVIL, MenuType.ANVIL.typed(AnvilView.class));
            assertThrows(IllegalArgumentException.class, () -> MenuType.GENERIC_9X3.typed(AnvilView.class));

            var tp = server.join("Menu");
            server.tick(3);
            CraftPlayer p = (CraftPlayer) Bukkit.getPlayer("Menu");
            InventoryView v = MenuType.GENERIC_9X3.create(p, Component.text("hi"));
            assertEquals(27, v.getTopInventory().getSize());
            assertThrows(UnsupportedFeature.class, () -> MenuType.ANVIL.create(p, Component.text("x")));
            assertTrue(v.getPlayer() == p);
        }
    }
}

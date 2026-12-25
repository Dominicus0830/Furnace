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

            int n = 0;
            for (var f : io.papermc.paper.registry.RegistryKey.class.getFields()) {
                if (!io.papermc.paper.registry.RegistryKey.class.isAssignableFrom(f.getType())) continue;
                var key = (io.papermc.paper.registry.RegistryKey<?>) f.get(null);
                @SuppressWarnings({"unchecked", "rawtypes"})
                Registry<?> r = io.papermc.paper.registry.RegistryAccess.registryAccess().getRegistry((io.papermc.paper.registry.RegistryKey) key);
                assertTrue(r != null, f.getName());
                n++;
            }
            assertEquals(30, n, "RegistryKey 상수 30개(1.21.1 의 29개 + 1.21.3 의 DATA_COMPONENT_TYPE)가 모두 RegistryAccess.getRegistry 로 나온다");

            var tp = server.join("Menu");
            server.tick(3);
            CraftPlayer p = (CraftPlayer) Bukkit.getPlayer("Menu");
            InventoryView v = MenuType.GENERIC_9X3.create(p, Component.text("hi"));
            assertEquals(27, v.getTopInventory().getSize());
            assertTrue(MenuType.BEACON.create(p, Component.text("x")) instanceof org.bukkit.inventory.view.BeaconView, "열리기 전에도 BeaconView");
            assertTrue(MenuType.ANVIL.create(p, Component.text("x")) instanceof AnvilView, "열리기 전에도 AnvilView");
            assertTrue(v.getPlayer() == p);
        }
    }
}

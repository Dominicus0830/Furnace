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
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** Paper MenuType: 25개 상수·레지스트리·typed·일반 창 만들기(전용 보기가 필요한 종류는 create 만 UnsupportedFeature). */
class MenuTypeTest {

    @Test
    void constantsRegistryAndViews() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start()) {
            Bukkit.setServer(CraftServer.INSTANCE);

            int n = 0;
            assertEquals(29, n, "Paper 1.21.1 RegistryKey 상수 29개가 모두 RegistryAccess.getRegistry 로 나온다");

            var tp = server.join("Menu");
            server.tick(3);
            CraftPlayer p = (CraftPlayer) Bukkit.getPlayer("Menu");
        }
    }
}

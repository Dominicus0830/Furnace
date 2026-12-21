package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import io.papermc.paper.event.player.PlayerItemCooldownEvent;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.OrderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** Bukkit setCooldown 길도 Paper ServerItemCooldowns.addCooldown 처럼 PlayerItemCooldownEvent 를 부르는가(취소·틱 바꾸기). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitItemCooldownEventTest {

    FurnaceTestServer server;
    org.domi.furnace.api.entity.Player player;
    final List<String> seen = new ArrayList<>();

    @BeforeAll
    void start() throws Exception {
        var jar = Jars.bukkit(java.nio.file.Files.createTempDirectory("itemcd").resolve("order.jar"), "plugin.yml", """
                name: Order
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.OrderPlugin
                api-version: '1.21'
                """, OrderPlugin.class);
        server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        player = server.join("ItemCd").player();
        server.tick(3);
        Bukkit.getPluginManager().registerEvents(new org.bukkit.event.Listener() {
            @org.bukkit.event.EventHandler
            public void on(PlayerItemCooldownEvent e) {
                seen.add(e.getType() + ":" + e.getCooldown());
                if (e.getType() == Material.SNOWBALL) e.setCancelled(true);
                if (e.getType() == Material.ENDER_PEARL) e.setCooldown(7);
            }
        }, Bukkit.getPluginManager().getPlugin("Order"));
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void setCooldownFiresEvent() {
        var p = Compat.player(player);
        p.setCooldown(Material.SNOWBALL, 20);
        assertFalse(p.hasCooldown(Material.SNOWBALL), "취소면 걸지 않는다");
        p.setCooldown(Material.ENDER_PEARL, 20);
        assertEquals(7, p.getCooldown(Material.ENDER_PEARL), "이벤트가 바꾼 틱");
        assertEquals(List.of("SNOWBALL:20", "ENDER_PEARL:20"), seen);
    }
}

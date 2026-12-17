package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.plugin.Plugin;
import org.domi.furnace.compat.paper.fixtures.JarCompiler;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Bukkit 플러그인 청크 티켓 API(Paper World/Chunk#…PluginChunkTicket) — 집합 의미(같은 플러그인·청크는 한 번), 조회, 풀기, 인자 검사. */
class BukkitPluginChunkTicketsTest {

    private static final String YML = """
            name: TicketUser
            version: '1'
            main: bpct.P
            api-version: '1.21'
            """;
    private static final String PLUGIN = """
            package bpct;
            public final class P extends org.bukkit.plugin.java.JavaPlugin {}
            """;

    @TempDir
    Path tmp;
    private FurnaceTestServer server;
    private World world;
    private Plugin plugin;

    @BeforeEach
    void start() throws Exception {
        Path jar = JarCompiler.jar(tmp.resolve("p.jar"), YML, Map.of("bpct.P", PLUGIN), Set.of());
        server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        world = Bukkit.getWorlds().get(0);
        plugin = Bukkit.getPluginManager().getPlugin("TicketUser");
    }

    @AfterEach
    void stop() { server.close(); }

    @Test
    void addQueryRemove() {
        assertTrue(world.addPluginChunkTicket(400, 400, plugin));
        assertFalse(world.addPluginChunkTicket(400, 400, plugin), "같은 플러그인·청크는 한 번만");
        assertEquals(List.of(plugin), List.copyOf(world.getPluginChunkTickets(400, 400)));
        assertEquals(List.of(), List.copyOf(world.getPluginChunkTickets(401, 400)));
        var all = world.getPluginChunkTickets();
        assertEquals(1, all.get(plugin).size());
        assertEquals(400, all.get(plugin).iterator().next().getX());
        assertEquals(List.of(plugin), List.copyOf(world.getChunkAt(400, 400).getPluginChunkTickets()));
        assertTrue(world.addPluginChunkTicket(402, 400, plugin));
        assertEquals(2, world.getPluginChunkTickets().get(plugin).size());
        assertTrue(world.removePluginChunkTicket(400, 400, plugin));
        assertFalse(world.removePluginChunkTicket(400, 400, plugin));
        world.removePluginChunkTickets(plugin);
        assertTrue(world.getPluginChunkTickets().isEmpty());
        assertTrue(world.getChunkAt(405, 400).addPluginChunkTicket(plugin));
        assertTrue(world.getChunkAt(405, 400).removePluginChunkTicket(plugin));
    }

    @Test
    void argumentsAreChecked() {
        assertThrows(IllegalArgumentException.class, () -> world.addPluginChunkTicket(1, 1, null));
        assertThrows(NullPointerException.class, () -> world.removePluginChunkTicket(1, 1, null));
        assertThrows(NullPointerException.class, () -> world.removePluginChunkTickets(null));
    }
}

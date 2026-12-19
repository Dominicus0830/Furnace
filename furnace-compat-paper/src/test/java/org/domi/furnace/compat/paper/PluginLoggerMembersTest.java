package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** Plugin.getSLF4JLogger·getComponentLogger 는 Bukkit 로거 이름을 쓴다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PluginLoggerMembersTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void loggersUseTheBukkitLoggerName() {
        var plugins = Bukkit.getPluginManager().getPlugins();
        assertTrue(plugins.length > 0);
        var pl = plugins[0];
        assertEquals(pl.getLogger().getName(), pl.getSLF4JLogger().getName());
        assertNotNull(pl.getComponentLogger());
    }
}

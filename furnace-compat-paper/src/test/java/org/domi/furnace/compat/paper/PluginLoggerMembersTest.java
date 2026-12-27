package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import java.nio.file.Path;
import java.util.Map;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** Plugin.getSLF4JLogger·getComponentLogger 의 로거 이름은 Paper 처럼 플러그인 이름이다(콘솔 줄 앞 [이름]). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PluginLoggerMembersTest {

    @org.junit.jupiter.api.io.TempDir static Path tmp;
    FurnaceTestServer server;

    @BeforeAll
    void start() throws Exception {
        RecorderPlugin.reset();
        Path jar = Jars.bukkit(tmp.resolve("recorder.jar"), """
                name: Recorder
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.RecorderPlugin
                api-version: '1.20'
                """, Map.of(), RecorderPlugin.class);
        server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void loggersUseTheBukkitLoggerName() {
        var pl = Bukkit.getPluginManager().getPlugin("Recorder");
        assertNotNull(pl);
        assertEquals(pl.getName(), pl.getSLF4JLogger().getName());
        assertNotNull(pl.getComponentLogger());
    }
}

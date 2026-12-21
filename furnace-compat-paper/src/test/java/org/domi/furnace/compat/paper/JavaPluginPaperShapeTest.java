package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.domi.furnace.compat.paper.fixtures.CommandProbe;
import org.domi.furnace.compat.paper.fixtures.JarCompiler;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Paper JavaPlugin 의 모양을 따르는 것(2026-12-21 실측: Multiverse·LagFixer·InstantRestock 은 getLogger 를 덮어쓰고, AuthMe 는 onEnable 안에서
 * setEnabled(false) 를 부른다).
 */
class JavaPluginPaperShapeTest {

    @TempDir
    Path tmp;

    @BeforeEach
    void reset() { CommandProbe.LOG.clear(); }

    private static final String LOGGER_MAIN = """
            package lg;
            import java.util.logging.Logger;
            import org.bukkit.plugin.java.JavaPlugin;
            import org.domi.furnace.compat.paper.fixtures.CommandProbe;
            public final class Main extends JavaPlugin {
                private final Logger mine = Logger.getLogger("lg-own");
                @Override public Logger getLogger() { return mine; }
                @Override protected java.io.File getFile() { return super.getFile(); }
                @Override public void onEnable() {
                    CommandProbe.LOG.add("logger:" + getLogger().getName());
                }
            }
            """;

    private static final String QUIT_MAIN = """
            package qt;
            import org.bukkit.plugin.java.JavaPlugin;
            import org.domi.furnace.compat.paper.fixtures.CommandProbe;
            public final class Main extends JavaPlugin {
                @Override public void onEnable() { CommandProbe.LOG.add("enable"); setEnabled(false); CommandProbe.LOG.add("after:" + isEnabled()); }
                @Override public void onDisable() { CommandProbe.LOG.add("disable"); }
            }
            """;

    @Test
    void getLoggerCanBeOverridden() throws Exception {
        Path jar = JarCompiler.jar(tmp.resolve("lg.jar"), "name: Lg\nversion: '1'\nmain: lg.Main\napi-version: '1.21'\n", Map.of("lg.Main", LOGGER_MAIN), Set.of(), List.of());
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start()) {
            assertTrue(CommandProbe.LOG.contains("logger:lg-own"), CommandProbe.LOG.toString());
            assertTrue(server.plugin("Lg").isEnabled());
        }
    }

    @Test
    void setEnabledFalseInsideOnEnableDisablesThePlugin() throws Exception {
        Path jar = JarCompiler.jar(tmp.resolve("qt.jar"), "name: Qt\nversion: '1'\nmain: qt.Main\napi-version: '1.21'\n", Map.of("qt.Main", QUIT_MAIN), Set.of(), List.of());
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start()) {
            assertTrue(CommandProbe.LOG.contains("disable"), CommandProbe.LOG.toString());
            assertTrue(CommandProbe.LOG.contains("after:false"), CommandProbe.LOG.toString());
            assertFalse(server.plugin("Qt").isEnabled());
        }
    }
    private static final String DISABLE_MAIN = """
            package dt;
            import org.bukkit.Bukkit;
            import org.bukkit.plugin.java.JavaPlugin;
            import org.domi.furnace.compat.paper.fixtures.CommandProbe;
            public final class Main extends JavaPlugin {
                @Override public void onDisable() {
                    try {
                        var w = Bukkit.getWorlds().get(0);
                        var spawn = w.getSpawnLocation();
                        CommandProbe.LOG.add("primary:" + Bukkit.isPrimaryThread());
                        CommandProbe.LOG.add("block:" + w.getBlockAt(spawn.getBlockX(), w.getMinHeight(), spawn.getBlockZ()).getType());
                    } catch (Throwable t) { CommandProbe.LOG.add("fail:" + t); }
                }
            }
            """;

    /** Paper 의 onDisable 은 주 스레드: 서버를 끌 때 블록·엔티티를 곧바로 읽는다(ClearLag 가 엔티티 PDC 를 읽는다, 2026-12-21). */
    @Test
    void onDisableAtShutdownRunsOnThePrimaryThreadAndReadsTheWorld() throws Exception {
        Path jar = JarCompiler.jar(tmp.resolve("dt.jar"), "name: Dt\nversion: '1'\nmain: dt.Main\napi-version: '1.21'\n", Map.of("dt.Main", DISABLE_MAIN), Set.of(), List.of());
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start()) {
            assertTrue(server.plugin("Dt").isEnabled());
        }
        assertTrue(CommandProbe.LOG.contains("primary:true"), CommandProbe.LOG.toString());
        assertTrue(CommandProbe.LOG.contains("block:BEDROCK"), CommandProbe.LOG.toString());
    }
}

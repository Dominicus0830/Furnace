package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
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

/** Paper 수명주기 3단계: paper-plugin.yml 의 bootstrapper·loader — 부르는 순서, createPlugin, 라이브러리 더하기, COMMANDS 부트스트랩 주인, 실패한 부트스트래퍼. */
class PaperBootstrapTest {

    @TempDir
    Path tmp;

    @BeforeEach
    void reset() {
        CommandProbe.LOG.clear();
        CommandProbe.handle = null;
    }

    private static final String LIB_HELPER = """
            package lib;
            public final class Helper { public static String hello() { return "lib-ok"; } }
            """;

    private static final String BOOT = """
            package bs;
            import io.papermc.paper.plugin.bootstrap.*;
            import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
            import org.bukkit.plugin.java.JavaPlugin;
            import org.domi.furnace.compat.paper.fixtures.CommandProbe;
            public final class Boot implements PluginBootstrap {
                @Override public void bootstrap(BootstrapContext ctx) {
                    CommandProbe.LOG.add("bootstrap:" + ctx.getPluginMeta().getName() + ":" + ctx.getDataDirectory().getFileName() + ":" + ctx.getPluginSource().getFileName());
                    ctx.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, e -> {
                        CommandProbe.LOG.add("commands:bootstrap:" + e.cause());
                        e.registrar().register(io.papermc.paper.command.brigadier.Commands.literal("bscmd").executes(c -> 1).build());
                    });
                }
                @Override public JavaPlugin createPlugin(PluginProviderContext ctx) {
                    CommandProbe.LOG.add("createPlugin:" + ctx.getConfiguration().getMainClass());
                    return new Main();
                }
            }
            """;

    private static final String MAIN = """
            package bs;
            import org.bukkit.plugin.java.JavaPlugin;
            import org.domi.furnace.compat.paper.fixtures.CommandProbe;
            public final class Main extends JavaPlugin {
                @Override public void onEnable() {
                    CommandProbe.LOG.add("enable");
                    try { CommandProbe.LOG.add("lib:" + Class.forName("lib.Helper", true, getClass().getClassLoader()).getMethod("hello").invoke(null)); }
                    catch (Throwable t) { CommandProbe.LOG.add("lib:missing"); }
                }
            }
            """;

    private static final String LOADER = """
            package bs;
            import io.papermc.paper.plugin.loader.*;
            import io.papermc.paper.plugin.loader.library.impl.JarLibrary;
            import org.domi.furnace.compat.paper.fixtures.CommandProbe;
            public final class Loader implements PluginLoader {
                @Override public void classloader(PluginClasspathBuilder b) {
                    CommandProbe.LOG.add("loader:" + b.getContext().getConfiguration().getName());
                    b.addLibrary(new JarLibrary((java.nio.file.Path) CommandProbe.handle));
                }
            }
            """;

    private static final String BAD_BOOT = """
            package bad;
            import io.papermc.paper.plugin.bootstrap.*;
            import org.domi.furnace.compat.paper.fixtures.CommandProbe;
            public final class Boot implements PluginBootstrap {
                @Override public void bootstrap(BootstrapContext ctx) { CommandProbe.LOG.add("bad:bootstrap"); throw new IllegalStateException("boom"); }
            }
            """;

    private static final String BAD_MAIN = """
            package bad;
            import org.bukkit.plugin.java.JavaPlugin;
            import org.domi.furnace.compat.paper.fixtures.CommandProbe;
            public final class Main extends JavaPlugin { @Override public void onEnable() { CommandProbe.LOG.add("bad:enable"); } }
            """;

    @Test
    void bootstrapperAndLoaderRunBeforeThePluginIsCreated() throws Exception {
        Path lib = JarCompiler.jar(tmp.resolve("lib.jar"), "name: Lib\nversion: '1'\nmain: lib.Helper\n", Map.of("lib.Helper", LIB_HELPER));
        CommandProbe.handle = lib;
        Path jar = JarCompiler.jar(tmp.resolve("bs.jar"), "paper-plugin.yml", """
                name: Bs
                version: '1'
                main: bs.Main
                api-version: '1.21'
                bootstrapper: bs.Boot
                loader: bs.Loader
                """, Map.of("bs.Boot", BOOT, "bs.Main", MAIN, "bs.Loader", LOADER), Set.of(), List.of());
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start()) {
            List<String> log = CommandProbe.LOG;
            assertEquals("loader:Bs", log.get(0), log.toString());
            assertEquals("bootstrap:Bs:Bs:bs.jar", log.get(1), log.toString());
            assertEquals("createPlugin:bs.Main", log.get(2), log.toString());
            assertTrue(log.contains("lib:lib-ok"), "loader 가 더한 jar 의 클래스가 플러그인에 보인다: " + log);
            assertTrue(log.contains("commands:bootstrap:INITIAL"), log.toString());
            assertTrue(log.indexOf("enable") < log.indexOf("commands:bootstrap:INITIAL"), log.toString());
            assertTrue(server.plugin("Bs").isEnabled());
        }
    }

    @Test
    void failedBootstrapperKeepsThePluginOut() throws Exception {
        Path jar = JarCompiler.jar(tmp.resolve("bad.jar"), "paper-plugin.yml", """
                name: Bad
                version: '1'
                main: bad.Main
                api-version: '1.21'
                bootstrapper: bad.Boot
                """, Map.of("bad.Boot", BAD_BOOT, "bad.Main", BAD_MAIN), Set.of(), List.of());
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start()) {
            assertTrue(CommandProbe.LOG.contains("bad:bootstrap"));
            assertFalse(CommandProbe.LOG.contains("bad:enable"));
            assertNull(server.plugin("Bad"));
        }
    }
}

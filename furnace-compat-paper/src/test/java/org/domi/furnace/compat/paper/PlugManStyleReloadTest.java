// PlugMan(X) 가 Bukkit 서버에서 플러그인을 바꿔 끼우는 순서를 그대로 따라 한다(BukkitPluginManager.unload·load):
// disablePlugin → 클래스로더의 plugin 필드 비우기 → 클래스로더 닫기 → (새 jar 로 바꿈) → loadPlugin(File) → onLoad → enablePlugin.
// 시험 jar 는 JarCompiler 로 그 자리에서 컴파일한다.
package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.Closeable;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.domi.furnace.compat.paper.fixtures.JarCompiler;
import org.domi.furnace.compat.paper.fixtures.WiringProbe;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlugManStyleReloadTest {

    private static String yml(String ver) {
        return """
                name: Swap
                version: '%s'
                main: swap.SwapPlugin
                api-version: '1.21'
                commands:
                  swapver: {}
                """.formatted(ver);
    }

    private static String plugin(String ver) {
        return """
                package swap;
                import org.bukkit.plugin.java.JavaPlugin;
                import org.domi.furnace.compat.paper.fixtures.WiringProbe;
                public final class SwapPlugin extends JavaPlugin {
                    @Override public void onLoad() { WiringProbe.LOG.add("load:%1$s"); }
                    @Override public void onEnable() {
                        WiringProbe.LOG.add("enable:%1$s");
                        getCommand("swapver").setExecutor((s, c, l, a) -> { WiringProbe.LOG.add("cmd:%1$s"); return true; });
                    }
                    @Override public void onDisable() { WiringProbe.LOG.add("disable:%1$s"); }
                }
                """.formatted(ver);
    }

    @TempDir
    Path tmp;

    @BeforeEach
    void reset() { WiringProbe.reset(); }

    @Test
    void unloadCloseThenLoadPluginSwapsTheJar() throws Exception {
        Path v1 = JarCompiler.jar(tmp.resolve("v1/swap.jar"), yml("1"), Map.of("swap.SwapPlugin", plugin("1")));
        Path v2 = JarCompiler.jar(tmp.resolve("v2/swap.jar"), yml("2"), Map.of("swap.SwapPlugin", plugin("2")));
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(v1).start()) {
            PluginManager pm = Bukkit.getPluginManager();
            Plugin old = pm.getPlugin("Swap");
            assertNotNull(old);
            assertTrue(old.isEnabled());

            // PlugMan unload
            pm.disablePlugin(old);
            ClassLoader cl = old.getClass().getClassLoader();
            Field f = cl.getClass().getDeclaredField("plugin");
            f.setAccessible(true);
            f.set(cl, null);
            ((Closeable) cl).close();
            assertNull(pm.getPlugin("Swap"), "클래스로더를 닫으면 내린 것으로 본다");
            assertTrue(WiringProbe.LOG.contains("disable:1"));

            // 새 jar 로 바꾼 뒤 PlugMan load
            Path live = server.directory().resolve("plugins/swap.jar");
            Files.delete(live);
            Files.copy(v2, live);
            Plugin fresh = pm.loadPlugin(live.toFile());
            assertNotNull(fresh);
            assertFalse(fresh.isEnabled(), "loadPlugin 은 켜지 않는다");
            assertFalse(WiringProbe.LOG.contains("load:2"), "loadPlugin 은 onLoad 를 부르지 않는다 — 부른 쪽이 부른다");
            fresh.onLoad();
            pm.enablePlugin(fresh);
            assertTrue(fresh.isEnabled());
            assertNotSame(old, fresh);
            assertEquals("2", fresh.getDescription().getVersion());
            assertTrue(WiringProbe.LOG.contains("enable:2"), WiringProbe.LOG.toString());
            assertEquals(1, pm.getPlugins().length);
            server.execute("swapver");
            server.tick();
            assertTrue(WiringProbe.LOG.contains("cmd:2"), "명령은 새 코드로: " + WiringProbe.LOG);
            assertFalse(WiringProbe.LOG.contains("cmd:1"));

            // 켜져 있는 플러그인 위에 다시 올리면 거절
            assertThrows(org.bukkit.plugin.InvalidPluginException.class, () -> pm.loadPlugin(live.toFile()));
        }
    }

    /** Paper 서버라고 본 관리자 플러그인의 순서: PaperPluginManagerImpl 의 instanceManager 목록에서 리플렉션으로 빼면 내려간다. */
    @Test
    @SuppressWarnings("unchecked")
    void removingFromPaperInstanceManagerListsUnloads() throws Exception {
        Path v1 = JarCompiler.jar(tmp.resolve("v1/swap.jar"), yml("1"), Map.of("swap.SwapPlugin", plugin("1")));
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(v1).start()) {
            PluginManager pm = Bukkit.getPluginManager();
            Object paper = io.papermc.paper.plugin.manager.PaperPluginManagerImpl.getInstance();
            Object instances = field(paper, "instanceManager");
            Map<String, Plugin> names = (Map<String, Plugin>) field(instances, "lookupNames");
            java.util.List<Plugin> list = (java.util.List<Plugin>) field(instances, "plugins");
            Plugin old = pm.getPlugin("Swap");
            assertEquals(old, names.get("swap"));
            assertEquals(java.util.List.of(old), list);

            pm.disablePlugin(old);
            names.remove("swap");
            list.removeIf(p -> p.getName().equals("Swap"));
            assertNull(pm.getPlugin("Swap"));
            assertTrue(list.isEmpty());
            assertTrue(names.isEmpty());

            Plugin fresh = pm.loadPlugin(server.directory().resolve("plugins/swap.jar").toFile());
            fresh.onLoad();
            pm.enablePlugin(fresh);
            assertTrue(fresh.isEnabled());
            assertNotSame(old, fresh);
            assertFalse(io.papermc.paper.plugin.entrypoint.LaunchEntryPointHandler.INSTANCE
                    .get(io.papermc.paper.plugin.entrypoint.Entrypoint.PLUGIN).getRegisteredProviders().iterator().hasNext());
        }
    }

    private static Object field(Object owner, String name) throws ReflectiveOperationException {
        Field f = owner.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(owner);
    }
}

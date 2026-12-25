package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import io.papermc.paper.plugin.configuration.PluginMeta;
import io.papermc.paper.plugin.entrypoint.classloader.PaperPluginClassLoader;
import io.papermc.paper.plugin.entrypoint.classloader.group.LockingClassLoaderGroup;
import io.papermc.paper.plugin.entrypoint.classloader.group.PaperPluginClassLoaderStorage;
import io.papermc.paper.plugin.entrypoint.classloader.group.SpigotPluginClassLoaderGroup;
import io.papermc.paper.plugin.entrypoint.classloader.group.StaticPluginClassLoaderGroup;
import io.papermc.paper.plugin.provider.classloader.ConfiguredPluginClassLoader;
import io.papermc.paper.plugin.provider.classloader.PaperClassLoaderStorage;
import io.papermc.paper.plugin.provider.classloader.PluginClassLoaderGroup;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.java.PluginClassLoader;
import org.domi.furnace.compat.paper.fixtures.JarCompiler;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Paper 의 플러그인 로더 보관소: 플러그인 로더는 ConfiguredPluginClassLoader 이고, 전역 묶음에서 다른 플러그인의 클래스를 찾고, 플러그인이 만든 로더도 올릴 수 있다. */
class PaperClassLoaderStorageTest {

    @TempDir
    Path tmp;

    private static String main(String pkg) {
        return "package " + pkg + "; public final class Main extends org.bukkit.plugin.java.JavaPlugin {}";
    }

    private static String box(String pkg) { return "package " + pkg + "; public final class Box {}"; }

    private static String yml(String name, String more) { return "name: " + name + "\nversion: '1'\nmain: " + name.toLowerCase() + ".Main\napi-version: '1.21'\n" + more; }

    /** Base ← Lib ← Mid(softdepend) ← User(depend), 따로 노는 Alone, paper-plugin.yml 인 Closed(Lib 에만 의존)·Open(has-open-classloader). */
    private FurnaceTestServer start() throws Exception {
        var b = FurnaceTestServer.builder().failFast(false).devMode(true);
        b.pluginJar(JarCompiler.jar(tmp.resolve("base.jar"), yml("Base", ""), Map.of("base.Main", main("base"))));
        b.pluginJar(JarCompiler.jar(tmp.resolve("lib.jar"), yml("Lib", "provides: [OldLib]\nsoftdepend: [Base]\n"), Map.of("lib.Main", main("lib"), "lib.Box", box("lib"))));
        b.pluginJar(JarCompiler.jar(tmp.resolve("mid.jar"), yml("Mid", "softdepend: [OldLib]\n"), Map.of("mid.Main", main("mid"))));
        b.pluginJar(JarCompiler.jar(tmp.resolve("user.jar"), yml("User", "depend: [Mid]\n"), Map.of("user.Main", main("user"))));
        b.pluginJar(JarCompiler.jar(tmp.resolve("alone.jar"), yml("Alone", ""), Map.of("alone.Main", main("alone"), "alone.Box", box("alone"))));
        b.pluginJar(JarCompiler.jar(tmp.resolve("closed.jar"), "paper-plugin.yml", yml("Closed", "dependencies:\n  server:\n    Lib: {load: BEFORE}\n"),
                Map.of("closed.Main", main("closed")), Set.of(), List.of()));
        b.pluginJar(JarCompiler.jar(tmp.resolve("open.jar"), "paper-plugin.yml", yml("Open", "has-open-classloader: true\n"),
                Map.of("open.Main", main("open")), Set.of(), List.of()));
        return b.start();
    }

    private static Plugin plugin(String name) {
        Plugin p = Bukkit.getPluginManager().getPlugin(name);
        assertNotNull(p, name);
        return p;
    }

    private static ConfiguredPluginClassLoader loader(String name) { return (ConfiguredPluginClassLoader) plugin(name).getClass().getClassLoader(); }

    /** 플러그인이 하는 그대로(Typewriter): 구현 클래스의 getGlobalGroup 을 리플렉션으로 부른다. */
    private static PluginClassLoaderGroup globalGroup() throws Exception {
        PaperClassLoaderStorage storage = PaperClassLoaderStorage.instance();
        return (PluginClassLoaderGroup) storage.getClass().getDeclaredMethod("getGlobalGroup").invoke(storage);
    }

    @Test
    void pluginLoadersHavePaperTypesAndKnowTheirPlugin() throws Exception {
        try (FurnaceTestServer server = start()) {
            for (String n : List.of("Lib", "Mid", "User", "Alone")) {
                PluginClassLoader l = assertInstanceOf(PluginClassLoader.class, loader(n));
                assertSame(plugin(n), l.getPlugin());
                assertEquals(n, l.getConfiguration().getName());
                assertInstanceOf(SpigotPluginClassLoaderGroup.class, ((LockingClassLoaderGroup) l.getGroup()).getParent());
                // PlugManX 가 끌 때 비우는 필드
                for (String f : List.of("plugin", "pluginInit")) {
                    var field = l.getClass().getDeclaredField(f);
                    field.setAccessible(true);
                    assertSame(plugin(n), field.get(l), f);
                }
                assertThrows(IllegalArgumentException.class, () -> l.initialize((JavaPlugin) plugin(n)), "한 로더에 플러그인은 하나");
            }
            assertInstanceOf(PaperPluginClassLoader.class, loader("Closed"));
            assertSame(plugin("Closed"), loader("Closed").getPlugin());
            assertInstanceOf(StaticPluginClassLoaderGroup.class, ((LockingClassLoaderGroup) loader("Closed").getGroup()).getParent());
            assertSame(globalGroup(), ((LockingClassLoaderGroup) loader("Open").getGroup()).getParent());
        }
    }

    @Test
    void groupsFindClassesTheWayPaperDoes() throws Exception {
        try (FurnaceTestServer server = start()) {
            Class<?> libBox = loader("Lib").loadClass("lib.Box", false, false, true);
            Class<?> aloneBox = loader("Alone").loadClass("alone.Box", false, false, true);
            PluginClassLoaderGroup global = globalGroup();
            assertSame(libBox, global.getClassByName("lib.Box", true, loader("Alone")));
            assertSame(aloneBox, global.getClassByName("alone.Box", true, loader("User")));
            assertNull(global.getClassByName("no.Such", true, loader("User")), "없으면 null");
            assertThrows(ClassNotFoundException.class, () -> loader("User").loadClass("java.lang.String", false, false, true), "라이브러리 없는 plugin.yml 은 부모 것을 안 준다");
            assertSame(String.class, global.getClassByName("java.lang.String", true, loader("Closed")), "paper-plugin.yml 의 라이브러리 로더는 서버가 부모다");

            PluginClassLoaderGroup closed = loader("Closed").getGroup();
            assertSame(libBox, closed.getClassByName("lib.Box", true, loader("Closed")), "의존한 플러그인");
            assertNull(closed.getClassByName("alone.Box", true, loader("Closed")), "의존하지 않은 플러그인");

            assertThrows(ClassNotFoundException.class, () -> loader("User").loadClass("lib.Box", false, false, true), "checkGlobal=false 는 자기 것만");
            assertSame(libBox, loader("User").loadClass("lib.Box", false, true, true));
        }
    }

    /** 자기 jar 에 서버와 같은 이름의 클래스를 담은 플러그인: 자기는 서버 것을 쓰므로, 남에게 자기 사본을 정의해 주면 안 된다(LinkageError). */
    @Test
    void aBundledCopyOfAServerClassIsNeverDefinedForOthers() throws Exception {
        Path jar = JarCompiler.jar(tmp.resolve("copy.jar"), "paper-plugin.yml", yml("Copy", ""),
                Map.of("copy.Main", main("copy"), "org.slf4j.Marker", "package org.slf4j; public interface Marker {}"), Set.of(), List.of());
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start()) {
            Class<?> serverOwn = org.slf4j.Marker.class;
            assertSame(serverOwn, globalGroup().getClassByName("org.slf4j.Marker", true, loader("Copy")));
            assertThrows(ClassNotFoundException.class, () -> loader("Copy").loadClass("org.slf4j.Marker", false, false, false));
            assertSame(serverOwn, ((ClassLoader) loader("Copy")).loadClass("org.slf4j.Marker"));
        }
    }

    @Test
    void dependenciesAreFollowedTransitively() throws Exception {
        try (FurnaceTestServer server = start()) {
            PluginMeta lib = plugin("Lib").getPluginMeta(), mid = plugin("Mid").getPluginMeta(), user = plugin("User").getPluginMeta(), alone = plugin("Alone").getPluginMeta();
            var pm = Bukkit.getPluginManager();
            assertTrue(pm.isTransitiveDependency(user, mid));
            assertTrue(pm.isTransitiveDependency(user, lib), "User → Mid → OldLib(Lib 이 provides)");
            assertFalse(pm.isTransitiveDependency(lib, user));
            assertTrue(pm.isTransitiveDependency(lib, plugin("Base").getPluginMeta()));
            assertFalse(pm.isTransitiveDependency(user, plugin("Base").getPluginMeta()), "내놓은 이름 너머로는 따라가지 않는다(Paper)");
            assertFalse(pm.isTransitiveDependency(user, alone));
            var context = ((PluginClassLoader) loader("User")).dependencyContext;
            assertTrue(context.hasDependency("OldLib"));
            assertFalse(context.hasDependency("Nope"));
        }
    }

    /** 플러그인이 스스로 만든 로더(실행 중에 만든 클래스)를 올리면 다른 플러그인이 그 클래스를 이름으로 찾는다. */
    @Test
    void aLoaderRegisteredByAPluginIsVisibleToTheOthers() throws Exception {
        try (FurnaceTestServer server = start()) {
            var storage = PaperClassLoaderStorage.instance();
            Foreign foreign = new Foreign(plugin("Alone").getPluginMeta());
            assertThrows(ClassNotFoundException.class, () -> loader("User").loadClass(Foreign.NAME, false, true, true));
            assertTrue(storage.registerUnsafePlugin(foreign));
            assertFalse(storage.registerUnsafePlugin(foreign), "두 번째는 거짓");
            assertSame(Foreign.class, ((ClassLoader) loader("User")).loadClass(Foreign.NAME));
            storage.unregisterClassloader(foreign);
            assertFalse(((PaperPluginClassLoaderStorage) storage).getGlobalGroup().getClassLoaders().contains(foreign));
        }
    }

    @Test
    void reloadedAndClosedPluginsLeaveTheStorage() throws Exception {
        var storage = (PaperPluginClassLoaderStorage) PaperClassLoaderStorage.instance();
        ConfiguredPluginClassLoader last;
        try (FurnaceTestServer server = start()) {
            ConfiguredPluginClassLoader old = loader("Alone");
            var reload = server.api().plugins().reload("Alone");
            for (int i = 0; i < 50 && !reload.isDone(); i++) server.tick();
            reload.get(10, TimeUnit.SECONDS);
            last = loader("Alone");
            assertNotSame(old, last);
            var global = storage.getGlobalGroup().getClassLoaders();
            assertFalse(global.contains(old), "옛 로더가 남으면 옛 클래스를 준다");
            assertTrue(global.contains(last));
            assertFalse(storage.getGroups().contains(old.getGroup()));
            assertSame(last.loadClass("alone.Box", false, false, true), globalGroup().getClassByName("alone.Box", true, loader("User")));
        }
        assertFalse(storage.getGlobalGroup().getClassLoaders().contains(last), "서버를 끄면 비운다");
    }

    /** 플러그인이 만든 로더 흉내: 클래스 하나만 준다. */
    private static final class Foreign implements ConfiguredPluginClassLoader {
        static final String NAME = "foreign.Made";
        private final PluginMeta meta;

        Foreign(PluginMeta meta) { this.meta = meta; }

        @Override public PluginMeta getConfiguration() { return meta; }

        @Override
        public Class<?> loadClass(String name, boolean resolve, boolean checkGlobal, boolean checkLibraries) throws ClassNotFoundException {
            if (name.equals(NAME)) return Foreign.class;
            throw new ClassNotFoundException(name);
        }

        @Override public void init(JavaPlugin plugin) {}

        @Override public JavaPlugin getPlugin() { return null; }

        @Override public PluginClassLoaderGroup getGroup() { return null; }

        @Override public void close() {}
    }
}

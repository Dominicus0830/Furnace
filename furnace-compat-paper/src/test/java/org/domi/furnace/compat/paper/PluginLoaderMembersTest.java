package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.util.Map;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.PluginLoader;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.java.JavaPluginLoader;
import org.junit.jupiter.api.Test;

/** Plugin#getPluginLoader·JavaPluginLoader·JavaPlugin 4인자 생성자·로더의 파일 필터와 이벤트 처리기 수집. */
@SuppressWarnings({"deprecation", "removal"})
class PluginLoaderMembersTest {

    public static final class TestPlugin extends JavaPlugin {
        public TestPlugin(JavaPluginLoader loader, PluginDescriptionFile d, File data, File file) { super(loader, d, data, file); }
    }

    public static final class L implements Listener {
        @EventHandler
        public void on(AsyncPlayerPreLoginEvent e) { }
    }

    @Test
    void manualConstructorAndLoader() throws Exception {
        var ts = org.domi.furnace.test.FurnaceTestServer.builder().failFast(false).start();
        try {
        org.bukkit.Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        var loader = new JavaPluginLoader(org.bukkit.Bukkit.getServer());
        var desc = new PluginDescriptionFile("Demo", "1.0", "x.Main");
        var plugin = new TestPlugin(loader, desc, new File("build/demo-data"), new File("demo.jar"));
        assertEquals("Demo", plugin.getName());
        assertFalse(plugin.isEnabled());
        PluginLoader pl = plugin.getPluginLoader();
        assertNotNull(pl);
        assertSame(pl, plugin.getPluginLoader());
        assertNotNull(plugin.getLog4JLogger());
        assertTrue(loader.getPluginFileFilters()[0].matcher("a.jar").find());
        assertFalse(loader.getPluginFileFilters()[0].matcher("a.txt").find());
        assertThrows(IllegalArgumentException.class, () -> new JavaPluginLoader(null));
        Map<?, ?> map = loader.createRegisteredListeners(new L(), plugin);
        assertTrue(map.containsKey(AsyncPlayerPreLoginEvent.class));
        } finally { ts.close(); }
    }
}

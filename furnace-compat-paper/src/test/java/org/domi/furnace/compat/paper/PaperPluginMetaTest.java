package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import io.papermc.paper.plugin.configuration.PluginMeta;
import java.util.List;
import java.util.Map;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.PluginLoadOrder;
import org.junit.jupiter.api.Test;

/** Paper PluginMeta: plugin.yml 설명 파일이 같은 필드를 Paper 이름으로 내준다(Paper PluginDescriptionFile 과 같다). */
class PaperPluginMetaTest {

    @Test
    void descriptionFileIsPluginMeta() throws Exception {
        PluginMeta m = new PluginDescriptionFile(Map.of("name", "Meta", "version", "1.2", "main", "a.b.Main", "prefix", "MT",
                "depend", List.of("Vault"), "softdepend", List.of("Soft"), "loadbefore", List.of("Late"), "provides", List.of("Alias"),
                "load", "STARTUP", "api-version", "1.21"));
        assertEquals("Meta", m.getName());
        assertEquals("Meta v1.2", m.getDisplayName());
        assertEquals("a.b.Main", m.getMainClass());
        assertEquals("MT", m.getLoggerPrefix());
        assertEquals(List.of("Vault"), m.getPluginDependencies());
        assertEquals(List.of("Soft"), m.getPluginSoftDependencies());
        assertEquals(List.of("Late"), m.getLoadBeforePlugins());
        assertEquals(List.of("Alias"), m.getProvidedPlugins());
        assertEquals(PluginLoadOrder.STARTUP, m.getLoadOrder());
        assertEquals("1.21", m.getAPIVersion());
    }
}

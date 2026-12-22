package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class ConfigNullKeyTest {

    /** Paper 는 값이 없는 키를 읽을 때 버린다. getKeys 에 남으면 플러그인의 설정 비교가 어긋난다. */
    @Test
    void keysWithoutValueAreNotLoaded() throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString("a:\n  name: x\n  lore:\nempty: ~\nonly:\n  inner: null\nlist:\n- null\n- 1\n");

        assertEquals(java.util.Set.of("a", "a.name", "only", "list"), config.getKeys(true));
        assertFalse(config.isSet("a.lore"));
        assertTrue(config.isConfigurationSection("only"));
        assertEquals(2, config.getList("list").size());
    }
}

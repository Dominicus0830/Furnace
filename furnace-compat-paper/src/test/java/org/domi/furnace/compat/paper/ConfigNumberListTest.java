package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

/** Bukkit MemorySection 의 byte·short·float·char 목록 읽기. */
class ConfigNumberListTest {

    @Test
    void numberListsSkipUnreadableEntries() throws Exception {
        var c = new YamlConfiguration();
        c.loadFromString("a: [1, '2', 300, x, true]\nb: [a, bc, 65]\n");
        assertEquals(List.of((byte) 1, (byte) 2, (byte) 44), c.getByteList("a"));
        assertEquals(List.of((short) 1, (short) 2, (short) 300), c.getShortList("a"));
        assertEquals(List.of(1.0F, 2.0F, 300.0F), c.getFloatList("a"));
        assertEquals(List.of('a', 'A'), c.getCharacterList("b"));
        assertEquals(List.of(), c.getByteList("missing"));
    }
}

package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

class BukkitPublicValuesTest {

    /** Paper 는 상수마다 같은 색을 돌려준다. */
    @Test
    void asBungeeKeepsTheColor() {
        for (ChatColor c : ChatColor.values()) {
            assertEquals(c.name().toLowerCase(java.util.Locale.ROOT).replace("magic", "obfuscated").replace("underline", "underline"),
                    c.asBungee().getName(), c.name());
        }
    }

    /** 플러그인이 직접 읽는 {@code Material.data}. */
    @Test
    void materialDataFieldIsTheBlockDataInterface() {
        assertEquals(org.bukkit.block.data.type.Stairs.class, Material.OAK_STAIRS.data);
        assertEquals(org.bukkit.block.data.type.Bed.class, Material.RED_BED.data);
        assertEquals(org.bukkit.material.MaterialData.class, Material.GOLD_BLOCK.data);
        assertEquals(org.bukkit.material.MaterialData.class, Material.DIAMOND.data);
        for (Material m : Material.values()) if (!m.isLegacy()) org.junit.jupiter.api.Assertions.assertNotNull(m.data, m.name());
    }

    /** OneBlock 이 리플렉션으로 읽는 Paper 의 이름 표. */
    @Test
    void byNameFieldHoldsEveryConstant() throws Exception {
        var field = Material.class.getDeclaredField("BY_NAME");
        field.setAccessible(true);
        var table = (java.util.Map<?, ?>) field.get(null);
        assertEquals(Material.values().length, table.size());
        assertEquals(Material.STONE, table.get("STONE"));
    }
}

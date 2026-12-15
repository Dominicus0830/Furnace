package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** Bukkit 발전 과제 진입: 데이터 팩이 없는 헤드리스 서버에서는 과제가 없고, 인자 검사는 Paper 와 같다(과제 내용은 AdvancementsApiTest). */
class BukkitAdvancementTest {

    @Test
    void lookupWithoutDataPacks() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            assertNull(Bukkit.getAdvancement(NamespacedKey.minecraft("story/root")));
            assertFalse(Bukkit.advancementIterator().hasNext());
            var e = assertThrows(IllegalArgumentException.class, () -> Bukkit.getAdvancement(null));
            assertEquals("NamespacedKey key cannot be null", e.getMessage());
            assertNull(org.bukkit.craftbukkit.advancement.CraftAdvancement.of("minecraft:story/root"));
            assertEquals(NamespacedKey.minecraft("story/root"), new org.bukkit.craftbukkit.advancement.CraftAdvancement("minecraft:story/root").getKey());
        }
    }
}

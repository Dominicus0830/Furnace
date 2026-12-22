package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.destroystokyo.paper.MaterialTags;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.loot.LootTables;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Paper API 에서 그대로 옮긴 값 목록(MaterialTags·LootTables)과 Registry 조회. */
class CopiedPaperApiTest {

    private static FurnaceTestServer server;

    @BeforeAll
    static void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        org.bukkit.Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    static void stop() { if (server != null) server.close(); }

    @Test
    void materialTags() {
        assertTrue(MaterialTags.DYES.isTagged(Material.RED_DYE));
        assertFalse(MaterialTags.DYES.isTagged(Material.STONE));
    }

    @Test
    void lootTablesAndRegistries() {
        assertEquals("minecraft:chests/simple_dungeon", LootTables.SIMPLE_DUNGEON.getKey().toString());
        assertSame(LootTables.SIMPLE_DUNGEON, Registry.LOOT_TABLES.get(LootTables.SIMPLE_DUNGEON.getKey()));
        assertEquals(Material.STONE, Registry.MATERIAL.get(net.kyori.adventure.key.Key.key("minecraft:stone")));
        assertSame(Registry.EFFECT, Registry.POTION_EFFECT_TYPE);
        assertNotNull(Registry.STATISTIC.get(NamespacedKey.minecraft("jump")));
    }
}

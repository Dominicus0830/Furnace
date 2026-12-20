package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.material.MaterialData;
import org.bukkit.material.Wool;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** 옛 Material(LEGACY_*)·MaterialData·ItemStack#getData 가 Paper 1.21.1 과 같은 모양인지. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class LegacyMaterialTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.start();
        Bukkit.setServer(CraftServer.INSTANCE);
    }

    @org.junit.jupiter.api.AfterAll
    void stop() { server.close(); }

    @Test
    void legacyConstantsExistAndReportLegacy() {
        Material w = Material.valueOf("LEGACY_WOOL");
        assertTrue(w.isLegacy());
        assertEquals(35, w.getId());
        assertEquals(Wool.class, w.getData());
        assertFalse(Material.STONE.isLegacy());
        assertThrows(IllegalArgumentException.class, Material.STONE::getId);
        assertThrows(IllegalArgumentException.class, Material.STONE::getData);
        assertThrows(IllegalArgumentException.class, w::getKey);
    }

    @Test
    void getNewDataBuildsTheDataClass() {
        MaterialData d = Material.valueOf("LEGACY_WOOL").getNewData((byte) 3);
        assertInstanceOf(Wool.class, d);
        assertEquals(3, d.getData());
    }

    @Test
    void toLegacyMapsModernMaterials() {
        assertEquals(Material.valueOf("LEGACY_STONE"), LegacyMaterials.toLegacy(Material.STONE));
        assertEquals(Material.valueOf("LEGACY_STONE"), LegacyMaterials.toLegacy(Material.valueOf("LEGACY_STONE")));
    }

    @Test
    void itemStackGetDataFollowsToLegacy() {
        ItemStack s = new ItemStack(Material.STONE);
        MaterialData d = s.getData();
        assertNotNull(d);
        assertEquals(Material.valueOf("LEGACY_STONE"), d.getItemType());
        s.setData(new MaterialData(Material.valueOf("LEGACY_STONE"), (byte) 2));
        assertEquals(2, s.getData().getData());
        assertThrows(IllegalArgumentException.class, () -> new ItemStack(Material.STONE).setData(new Wool()));
    }

    @Test
    void matchMaterialWithLegacyName() {
        assertEquals(Material.STONE, Material.matchMaterial("stone", false));
        assertEquals(Material.WHITE_WOOL, Material.getMaterial("WOOL", true)); // Paper: LEGACY_ 를 찾고 fromLegacy 로 현대 상수
    }
}

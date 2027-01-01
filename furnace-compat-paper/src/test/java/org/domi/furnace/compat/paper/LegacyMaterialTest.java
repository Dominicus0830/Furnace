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

    /** Paper 1.21.1: 옛 상수와 데이터 값으로 만든 스택은 바로 지금 종류가 된다. 블록과 아이템이 다른 상수는 아이템 쪽을 고른다. */
    @Test
    @SuppressWarnings("deprecation")
    void legacyStacksKeepTheirDataValue() {
        assertEquals(Material.RED_WOOL, new ItemStack(Material.LEGACY_WOOL, 1, (short) 14).getType());
        assertThrows(IllegalArgumentException.class, () -> new ItemStack(Material.LEGACY_WOOL, 2, (short) 0, (byte) 5));   // Paper: 바꾼 지금 종류에 createData 를 불러 예외
        assertEquals(Material.LIME_WOOL, new ItemStack(Material.LEGACY_WOOL, 2, (short) 5).getType());
        assertEquals(Material.WHITE_WOOL, new ItemStack(Material.LEGACY_WOOL).getType());
        assertEquals(Material.GRANITE, new ItemStack(Material.LEGACY_STONE, 1, (short) 1).getType());
        assertEquals(Material.CREEPER_SPAWN_EGG, new ItemStack(Material.LEGACY_MONSTER_EGG, 1, (short) 50).getType());
        ItemStack sword = new ItemStack(Material.LEGACY_IRON_SWORD, 1, (short) 5);
        assertEquals(Material.IRON_SWORD, sword.getType());
        assertEquals(5, sword.getDurability());
        ItemStack s = new ItemStack(Material.STONE);
        s.setType(Material.LEGACY_WOOL);
        assertEquals(Material.WHITE_WOOL, s.getType());
    }

    /** Paper ItemStack.deserialize: v 가 없으면 옛 이름·데이터 값, v 가 있으면 그 판의 이름을 지금 이름으로 바꾼다. */
    @Test
    void oldItemMapsBecomeModernItems() {
        ItemStack wool = ItemStack.deserialize(java.util.Map.of("type", "WOOL", "damage", 14));
        assertEquals(Material.RED_WOOL, wool.getType());
        assertEquals(0, wool.getDurability());
        ItemStack sword = ItemStack.deserialize(java.util.Map.of("type", "DIAMOND_SWORD", "damage", 14));
        assertEquals(Material.DIAMOND_SWORD, sword.getType());
        assertEquals(14, sword.getDurability(), "도구의 damage 는 내구도다");
        assertEquals(Material.SHORT_GRASS, ItemStack.deserialize(java.util.Map.of("v", 3465, "type", "GRASS")).getType());
    }
}

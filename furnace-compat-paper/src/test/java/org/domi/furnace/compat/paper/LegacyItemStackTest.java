package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.Map;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 1.13 전 재료 이름(LEGACY_)과 데이터 값. 정답은 Paper 1.20.1(196) 서버 클래스로 같은 호출을 돌려 얻었다. */
@SuppressWarnings("deprecation")
class LegacyItemStackTest {

    static FurnaceTestServer server;

    @BeforeAll
    static void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        org.bukkit.Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    static void stop() { server.close(); }

    /** 데이터 값은 서버 아이템이 될 때 지금 종류를 고른다. Bukkit 쪽에는 옛 이름과 내구도로 남는다. */
    @Test
    void dataValuePicksTheItem() {
        Object[][] rows = {
            {Material.LEGACY_WOOL, 0, "white_wool"}, {Material.LEGACY_WOOL, 14, "red_wool"}, {Material.LEGACY_INK_SACK, 4, "lapis_lazuli"},
            {Material.LEGACY_INK_SACK, 14, "orange_dye"}, {Material.LEGACY_SKULL_ITEM, 3, "player_head"}, {Material.LEGACY_SKULL_ITEM, 4, "creeper_head"},
            {Material.LEGACY_STONE, 3, "diorite"}, {Material.LEGACY_STONE, 14, "stone"}, {Material.LEGACY_DIAMOND_SWORD, 0, "diamond_sword"},
        };
        for (Object[] r : rows) {
            ItemStack s = new ItemStack((Material) r[0], 3, ((Integer) r[1]).shortValue());
            assertEquals(r[0], s.getType());
            assertEquals(((Integer) r[1]).shortValue(), s.getDurability(), "" + r[0]);
            assertEquals("minecraft:" + r[2], CompatItems.toFurnace(s).type(), r[0] + ":" + r[1]);
            assertEquals(3, CompatItems.toFurnace(s).amount());
        }
    }

    /** 옛 파일(damage 키)을 읽으면 그 자리에서 지금 종류가 되고, 데이터 값이던 내구도는 0 이 된다. */
    @Test
    void oldFilesBecomeModernItems() {
        ItemStack wool = ItemStack.deserialize(Map.of("type", "WOOL", "damage", 14));
        assertEquals(Material.RED_WOOL, wool.getType());
        assertEquals(0, wool.getDurability());
        assertFalse(wool.hasItemMeta());
        ItemStack sword = ItemStack.deserialize(Map.of("type", "DIAMOND_SWORD", "damage", 14));
        assertEquals(Material.DIAMOND_SWORD, sword.getType());
        assertEquals(14, sword.getDurability(), "도구의 내구도는 데이터 값이 아니다");
    }

    @Test
    void throwablePotionsReportTheDrinkTime() {
        for (Material m : new Material[] {Material.POTION, Material.SPLASH_POTION, Material.LINGERING_POTION}) assertEquals(32, new ItemStack(m).getMaxItemUseDuration(), "" + m);
    }
}

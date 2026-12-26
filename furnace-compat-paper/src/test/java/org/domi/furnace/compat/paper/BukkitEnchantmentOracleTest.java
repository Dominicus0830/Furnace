package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityCategory;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 플러그인이 보는 Bukkit Enchantment 39종의 값을 바닐라 1.20.1 에서 뽑은 정답(ExportEnchantmentOracle, 서버 모듈의 시험 자료)과 견준다. */
class BukkitEnchantmentOracleTest {

    private static final Path ORACLE = Path.of("../furnace-server/src/test/resources/enchantment/oracle_1.20.1.txt");
    private static final Map<String, EquipmentSlot> SLOTS = Map.of("mainhand", EquipmentSlot.HAND, "offhand", EquipmentSlot.OFF_HAND,
            "feet", EquipmentSlot.FEET, "legs", EquipmentSlot.LEGS, "chest", EquipmentSlot.CHEST, "head", EquipmentSlot.HEAD);

    private static FurnaceTestServer server;
    private static List<String[]> lines;

    @BeforeAll
    static void start() throws Exception {
        server = FurnaceTestServer.builder().start();
        lines = Files.readAllLines(ORACLE).stream().filter(l -> !l.startsWith("#")).map(l -> l.split("\t", -1)).toList();
    }

    @AfterAll
    static void stop() { server.close(); }

    private static List<String[]> lines(String kind) {
        List<String[]> out = lines.stream().filter(l -> l[0].equals(kind)).toList();
        assertEquals(39, out.size(), kind);
        return out;
    }

    private static Enchantment of(String id) { return Enchantment.getByKey(NamespacedKey.fromString(id)); }

    @Test
    void valuesMatchVanilla() {
        List<String> ids = new ArrayList<>();
        for (String[] l : lines("E")) {
            Enchantment e = of(l[1]);
            ids.add(l[1]);
            assertEquals(l[2], e.getRarity().name(), l[1]);
            assertEquals(1, e.getStartLevel(), l[1]);
            assertEquals(Integer.parseInt(l[4]), e.getMaxLevel(), l[1]);
            assertEquals(Boolean.parseBoolean(l[5]), e.isTreasure(), l[1]);
            assertEquals(Boolean.parseBoolean(l[6]), e.isCursed(), l[1]);
            assertEquals(Boolean.parseBoolean(l[7]), e.isTradeable(), l[1]);
            assertEquals(Boolean.parseBoolean(l[8]), e.isDiscoverable(), l[1]);
            var slots = new TreeSet<EquipmentSlot>();
            for (String s : l[9].split(",")) slots.add(SLOTS.get(s));
            assertEquals(slots, new TreeSet<>(e.getActiveSlots()), l[1]);
        }
        assertEquals(new TreeSet<>(ids), keys());
    }

    private static TreeSet<String> keys() {
        var out = new TreeSet<String>();
        for (Enchantment e : Enchantment.values()) out.add(e.getKey().toString());
        return out;
    }

    @Test
    void itemsConflictsAndDamageMatchVanilla() {
        for (String[] l : lines("C")) {
            Enchantment e = of(l[1]);
            List<String> on = new ArrayList<>();
            for (Material m : Material.values()) {
                if (m.isLegacy() || !m.isItem() || m == Material.AIR) continue;
                if (e.canEnchantItem(new ItemStack(m))) on.add(m.getKey().toString());
            }
            assertEquals(new TreeSet<>(List.of(l[2].split(" "))), new TreeSet<>(on), l[1]);
        }
        for (String[] l : lines("X")) {
            var not = new TreeSet<String>();
            for (Enchantment o : Enchantment.values()) if (of(l[1]).conflictsWith(o)) not.add(o.getKey().toString());
            assertEquals(new TreeSet<>(List.of(l[2].split(" "))), not, l[1]);
        }
        Map<String, EntityCategory> categories = Map.of("UNDEFINED", EntityCategory.NONE, "UNDEAD", EntityCategory.UNDEAD,
                "ARTHROPOD", EntityCategory.ARTHROPOD, "WATER", EntityCategory.WATER);
        for (String[] l : lines("D")) {
            for (int i = 2; i < l.length; i++) {
                String[] kv = l[i].split("="), want = kv[1].split(" ");
                for (int lv = 1; lv <= want.length; lv++) {
                    assertEquals(Float.parseFloat(want[lv - 1]), of(l[1]).getDamageIncrease(lv, categories.get(kv[0])), l[1] + " " + kv[0] + " " + lv);
                }
            }
        }
    }
}

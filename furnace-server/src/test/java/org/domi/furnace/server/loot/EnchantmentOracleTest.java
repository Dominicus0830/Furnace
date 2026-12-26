// 인챈트 39종·모루 수리 재료·양조 표를 바닐라 1.20.1 에서 뽑은 정답(ExportEnchantmentOracle)과 견준다.
package org.domi.furnace.server.loot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.Enchants;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.MobType;
import org.domi.furnace.server.effect.Potions;
import org.domi.furnace.server.item.EnchantTools;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.item.PotionBrewing;
import org.domi.furnace.server.item.RepairMaterials;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.net.registry.TagSet;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class EnchantmentOracleTest {

    private static final List<String> LINES = new ArrayList<>();
    private static List<String> items;

    @BeforeAll
    static void read() throws Exception {
        try (InputStream in = EnchantmentOracleTest.class.getResourceAsStream("/enchantment/oracle_1.20.1.txt")) {
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) if (!line.startsWith("#")) LINES.add(line);
        }
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
        ItemContext.installTags(TagSet.load("registries/tags-" + GameVersion.RESOURCE_TAG + ".txt"));
        items = new ArrayList<>();
        for (String name; (name = ItemContext.name("minecraft:item", items.size())) != null; ) items.add(name);
    }

    private static List<String> lines(String kind) {
        List<String> out = LINES.stream().filter(l -> l.startsWith(kind + "\t")).toList();
        assertFalse(out.isEmpty(), kind);
        return out;
    }

    private static String items(Predicate<String> test) {
        return String.join(" ", items.stream().filter(i -> !i.equals("minecraft:air") && test.test(i)).toList());
    }

    private static ItemStack one(String item) { return new ItemStack(ItemContext.id("minecraft:item", item), 1); }

    @Test
    void definitionsMatchVanilla() {
        List<String> mine = new ArrayList<>();
        for (Enchantment e : Enchantment.VANILLA.values()) {
            List<String> on = new ArrayList<>(), cost = new ArrayList<>();
            for (String s : new String[] {"mainhand", "offhand", "feet", "legs", "chest", "head"}) if (e.matchingSlot(s)) on.add(s);
            for (int l = 1; l <= e.maxLevel() + 2; l++) cost.add(e.minCost(l) + "-" + e.maxCost(l));
            mine.add(String.join("\t", "E", e.id(), e.rarity().name(), "" + e.weight(), "" + e.maxLevel(), "" + e.treasure(), "" + e.curse(),
                    "" + e.tradeable(), "" + e.discoverable(), String.join(",", on), String.join(" ", cost)));
        }
        assertEquals(String.join("\n", lines("E")), String.join("\n", mine));
    }

    @Test
    void itemsAndConflictsMatchVanilla() {
        List<String> on = new ArrayList<>(), category = new ArrayList<>(), not = new ArrayList<>();
        for (Enchantment e : Enchantment.VANILLA.values()) {
            on.add("C\t" + e.id() + "\t" + items(i -> e.supports(i, null)));
            category.add("T\t" + e.id() + "\t" + items(i -> e.isPrimaryItem(new LootStack(i, 1), null)));
            not.add("X\t" + e.id() + "\t" + String.join(" ", Enchantment.VANILLA.values().stream()
                    .filter(o -> !Enchantment.areCompatible(e, o, null)).map(Enchantment::id).toList()));
        }
        assertEquals(String.join("\n", lines("C")), String.join("\n", on));
        assertEquals(String.join("\n", lines("T")), String.join("\n", category));
        assertEquals(String.join("\n", lines("X")), String.join("\n", not));
    }

    @Test
    void damageBonusMatchesVanilla() {
        List<String> mine = new ArrayList<>();
        for (String id : Enchantment.VANILLA.keySet()) {
            StringBuilder d = new StringBuilder("D\t" + id);
            for (MobType t : new MobType[] {MobType.UNDEFINED, MobType.UNDEAD, MobType.ARTHROPOD, MobType.WATER}) {
                d.append('\t').append(t.name()).append('=');
                for (int l = 1; l <= 6; l++) d.append(l == 1 ? "" : " ").append(Enchants.damageBonus(EnchantTools.enchant(one("minecraft:stick"), id, l), t));
            }
            mine.add(d.toString());
        }
        assertEquals(String.join("\n", lines("D")), String.join("\n", mine));
    }

    @Test
    void repairMaterialsMatchVanilla() {
        List<String> mine = new ArrayList<>();
        for (String tool : items) {
            String with = items(i -> RepairMaterials.isValidRepairItem(one(tool), one(i)));
            if (!with.isEmpty()) mine.add("R\t" + tool + "\t" + with);
        }
        assertEquals(String.join("\n", lines("R")), String.join("\n", mine));
    }

    @Test
    void brewingMatchesVanilla() {
        assertEquals(lines("I").get(0), "I\t" + items(i -> PotionBrewing.isIngredient(one(i))));
        List<String> mine = new ArrayList<>();
        for (String bottle : List.of("potion", "splash_potion", "lingering_potion", "glass_bottle", "tipped_arrow")) {
            for (String potion : Potions.names()) {
                ItemStack from = PotionBrewing.createItemStack("minecraft:" + bottle, potion);
                for (String i : items) {
                    if (i.equals("minecraft:air") || !PotionBrewing.hasMix(from, one(i))) continue;
                    ItemStack to = PotionBrewing.mix(one(i), from);
                    mine.add(String.join("\t", "B", "minecraft:" + bottle, potion, i, ItemTools.itemName(to), PotionBrewing.potionOf(to)));
                }
            }
        }
        assertEquals(String.join("\n", lines("B")), String.join("\n", mine));
    }
}

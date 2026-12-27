package org.domi.furnace.server.loot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.internal.CustomEnchantment;
import org.domi.furnace.api.internal.CustomEnchantments;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.item.EnchantTools;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.net.registry.TagSet;
import org.domi.furnace.server.world.gen.noise.XoroshiroRandomSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 플러그인이 넣은 마법 부여: 없으면 뽑기가 바닐라와 난수까지 같고, 있으면 바닐라 뒤에 붙어 등록한 규칙대로 고른다. */
class PluginEnchantmentTest {

    private static LootRegistries regs;

    @BeforeAll
    static void load() throws Exception {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
        ItemContext.installTags(TagSet.load("registries/tags-" + GameVersion.RESOURCE_TAG + ".txt"));
        regs = VanillaChestLootTest.vanillaLoot().registries();
    }

    @AfterEach
    void clear() { CustomEnchantments.clear(); }

    /** 검에만 붙는 보물 아닌 것. 비용은 늘 걸리게, 날카로움과는 함께 못 붙는다. */
    private record Fake(String id, boolean treasure) implements CustomEnchantment {
        @Override public int rarity() { return 0; }
        @Override public int minLevel() { return 2; }
        @Override public int maxLevel() { return 3; }
        @Override public int minCost(int level) { return 1; }
        @Override public int maxCost(int level) { return 1000; }
        @Override public boolean curse() { return false; }
        @Override public boolean tradeable() { return true; }
        @Override public boolean discoverable() { return true; }
        @Override public boolean canEnchant(String item) { return item.endsWith("_sword"); }
        @Override public boolean isPrimaryItem(String item) { return item.endsWith("_sword"); }
        @Override public boolean compatibleWith(String other) { return !other.equals("minecraft:sharpness"); }
        @Override public Text fullName(int level) { return Text.text("Fake " + level); }
    }

    private static List<String> draws() {
        List<String> out = new ArrayList<>();
        for (String item : List.of("minecraft:diamond_sword", "minecraft:iron_pickaxe", "minecraft:bow", "minecraft:book")) {
            for (long seed = 0; seed < 100; seed++) {
                var random = new XoroshiroRandomSource(seed);
                for (var e : Enchantments.selectForTable(random, item, 30, regs)) out.add(e.id() + " " + e.level());
                out.add("다음 난수 " + random.nextInt(1_000_000));
            }
        }
        return out;
    }

    @Test
    void vanillaDrawsAreUnchangedWithoutPluginEnchantments() {
        assertSame(Enchantment.VANILLA, Enchantment.all());
        List<String> before = draws();
        CustomEnchantments.add(new Fake("test:edge", false));
        assertNotEquals(before, draws(), "넣으면 뽑기에 들어온다");
        CustomEnchantments.clear();
        assertEquals(before, draws());
    }

    @Test
    void addedAfterVanillaAndFollowsItsRules() {
        CustomEnchantments.add(new Fake("test:edge", false));
        CustomEnchantments.add(new Fake("test:relic", true));
        List<String> table = Enchantments.candidates(false, regs).stream().map(Enchantment::id).toList();
        assertEquals("test:edge", table.get(table.size() - 1), "바닐라 뒤에");
        assertFalse(table.contains("test:relic"), "보물은 부여대에 안 나온다");
        assertTrue(Enchantments.candidates(true, regs).stream().anyMatch(e -> e.id().equals("test:relic")));
        assertEquals(Enchantment.VANILLA.size(), Enchantment.numericId("test:edge"));
        assertEquals(Enchantment.VANILLA.size() + 1, Enchantment.numericId("test:relic"));

        Enchantment edge = regs.enchantment("test:edge");
        assertFalse(Enchantment.areCompatible(edge, regs.enchantment("minecraft:sharpness"), regs));
        assertFalse(Enchantment.areCompatible(regs.enchantment("minecraft:sharpness"), edge, regs));
        assertTrue(Enchantment.areCompatible(edge, regs.enchantment("minecraft:knockback"), regs));
        assertTrue(edge.isSupportedItem(new LootStack("minecraft:iron_sword", 1), regs));
        assertFalse(edge.isSupportedItem(new LootStack("minecraft:bow", 1), regs));
        assertEquals(Text.text("Fake 2"), EnchantTools.fullName("test:edge", 2));

        boolean seen = false;
        for (long seed = 0; seed < 200; seed++) {
            List<String> ids = new ArrayList<>();
            for (var e : Enchantments.selectForTable(new XoroshiroRandomSource(seed), "minecraft:diamond_sword", 30, regs)) {
                ids.add(e.id());
                if (e.id().equals("test:edge")) {
                    seen = true;
                    assertTrue(e.level() >= 2 && e.level() <= 3);
                }
            }
            assertFalse(ids.contains("test:edge") && ids.contains("minecraft:sharpness"), ids.toString());
        }
        assertTrue(seen);
    }
}

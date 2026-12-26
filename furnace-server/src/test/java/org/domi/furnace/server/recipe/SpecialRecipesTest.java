// 특수 제작 시험: 바닐라 레시피 파일의 특수 종류를 실제 격자로 — 염색 평균색, 불꽃놀이, 깃발 복제, 책·지도 복제, 수리, 방패 장식, 셜커 염색, 스튜, 물약 화살, 장식 단지.
package org.domi.furnace.server.recipe;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.item.PotionItems;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.item.TagItems;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class SpecialRecipesTest {

    static RecipeManager rm;

    @BeforeAll
    static void load() throws Exception {
        rm = TestRecipes.manager();
        assumeTrue(rm != null, "로컬 바닐라 데이터 없음");
    }

    static ItemStack item(String name) { return TestRecipes.item(name, 1); }

    static CraftingInput grid(int w, int h, ItemStack... stacks) {
        List<ItemStack> l = new ArrayList<>(List.of(stacks));
        return CraftingInput.of(w, h, l);
    }

    static CraftingInput row(ItemStack... stacks) { return grid(stacks.length, 1, stacks); }

    static ItemStack craft(CraftingInput in) {
        var e = rm.findCrafting(in, null);
        assertNotNull(e, "레시피가 있어야 한다");
        return e.recipe().assemble(in, rm.context());
    }

    static String name(ItemStack s) { return ItemContext.name("minecraft:item", s.itemId()); }

    @Test
    void armorDye_singleDyeAndAverage() {
        ItemStack out = craft(row(item("leather_chestplate"), item("red_dye")));
        assertEquals("minecraft:leather_chestplate", name(out));
        assertEquals("11546150", TagItems.at(out, "display.color"));
        ItemStack two = craft(row(item("leather_chestplate"), item("red_dye"), item("blue_dye")));
        assertEquals("11359128", TagItems.at(two, "display.color"));
    }

    @Test
    void armorDye_needsDyeAndOneGarment() {
        assertNull(rm.findCrafting(row(item("leather_chestplate"), item("stone")), null));
        assertNull(rm.findCrafting(row(item("leather_chestplate"), item("leather_boots"), item("red_dye")), null));
    }

    @Test
    void fireworkStar_thenFade_thenRocket() {
        ItemStack star = craft(grid(3, 1, item("gunpowder"), item("red_dye"), item("feather")));
        assertEquals("minecraft:firework_star", name(star));
        assertEquals("{Colors:[I;11743532],Type:4b}", TagItems.sorted(star.tag().get("Explosion")));
        ItemStack full = craft(grid(5, 1, item("gunpowder"), item("blue_dye"), item("diamond"), item("glowstone_dust"), item("fire_charge")));
        assertEquals("{Colors:[I;2437522],Flicker:1b,Trail:1b,Type:1b}", TagItems.sorted(full.tag().get("Explosion")));
        ItemStack faded = craft(row(star, item("green_dye")));
        assertEquals("[I;3887386]", TagItems.at(faded, "Explosion.FadeColors"));
        ItemStack rocket = craft(grid(4, 1, item("paper"), item("gunpowder"), item("gunpowder"), faded));
        assertEquals("minecraft:firework_rocket", name(rocket));
        assertEquals(3, rocket.count());
        assertEquals("{Explosions:[{Colors:[I;11743532],FadeColors:[I;3887386],Type:4b}],Flight:2b}", TagItems.sorted(rocket.tag().get("Fireworks")));
        assertNull(rm.findCrafting(row(item("paper"), item("gunpowder"), item("gunpowder"), item("gunpowder"), item("gunpowder")), null), "화약은 3개까지");
    }

    @Test
    void mapCloning_makesNPlusOne() {
        ItemStack filled = new ItemStack(item("filled_map").itemId(), 1);
        ItemStack out = craft(grid(3, 1, filled, item("map"), item("map")));
        assertEquals("minecraft:filled_map", name(out));
        assertEquals(3, out.count());
    }

    @Test
    void bookCloning_incrementsGeneration_andKeepsOriginalInGrid() {
        ItemStack book = TagItems.with(item("written_book"), "{title:\"T\",author:\"A\"}");
        CraftingInput in = grid(3, 1, book, item("writable_book"), item("writable_book"));
        ItemStack out = craft(in);
        assertEquals(2, out.count());
        assertEquals("{author:\"A\",generation:1,title:\"T\"}", TagItems.sorted(out.tag().nbt()));
        List<ItemStack> rem = rm.remainingItems(in, null);
        assertEquals(1, rem.stream().filter(s -> !s.isEmpty() && name(s).equals("minecraft:written_book")).count(), "원본 책은 격자에 남는다");
        // 사본의 사본(generation 2)은 못 만든다
        ItemStack copyOfCopy = TagItems.with(item("written_book"), "{title:\"T\",author:\"A\",generation:2}");
        assertTrue(rm.findCrafting(grid(2, 1, copyOfCopy, item("writable_book")), null) == null || craft(grid(2, 1, copyOfCopy, item("writable_book"))).isEmpty());
    }

    @Test
    void bookCloning_needsTaggedBook() {
        assertNull(rm.findCrafting(grid(2, 1, item("written_book"), item("writable_book")), null), "태그 없는 책은 1.20.1 에서 안 맞는다");
    }

    @Test
    void repair_combinesDurabilityPlusFivePercent() {
        ItemStack a = ItemTools.withDamage(item("iron_pickaxe"), 100);
        ItemStack b = ItemTools.withDamage(item("iron_pickaxe"), 200);
        ItemStack out = craft(row(a, b));
        assertEquals("minecraft:iron_pickaxe", name(out));
        int max = ItemTools.maxDamage(a);
        int expected = Math.max(max - ((max - 100) + (max - 200) + max * 5 / 100), 0);
        assertEquals(expected, ItemTools.damage(out));
        assertNull(rm.findCrafting(row(a, item("iron_axe")), null), "같은 아이템끼리만");
    }

    @Test
    void bannerDuplicate_needsPatternedAndBlankOfSameColor() {
        ItemStack patterned = TagItems.with(item("white_banner"), "{BlockEntityTag:{Patterns:[{Pattern:\"bo\",Color:14}],id:\"minecraft:banner\"}}");
        ItemStack out = craft(row(patterned, item("white_banner")));
        assertEquals(1, out.count());
        assertEquals(patterned.tag(), out.tag());
        List<ItemStack> rem = rm.remainingItems(row(patterned, item("white_banner")), null);
        assertEquals(1, rem.stream().filter(s -> !s.isEmpty()).count(), "무늬 있는 깃발은 격자에 남는다");
        assertNull(rm.findCrafting(row(patterned, item("red_banner")), null), "색이 다르면 안 된다");
    }

    @Test
    void shieldDecoration_copiesPatternsAndBaseColor() {
        ItemStack banner = TagItems.with(item("red_banner"), "{BlockEntityTag:{Patterns:[{Pattern:\"bo\",Color:0}],id:\"minecraft:banner\"}}");
        ItemStack out = craft(row(item("shield"), banner));
        assertEquals("minecraft:shield", name(out));
        assertEquals("{Base:14,Patterns:[{Color:0,Pattern:\"bo\"}],id:\"minecraft:banner\"}", TagItems.sorted(out.tag().get("BlockEntityTag")));
    }

    @Test
    void shieldDecoration_rejectsShieldThatAlreadyHasBlockData() {
        ItemStack colored = TagItems.with(item("shield"), "{BlockEntityTag:{Base:3,id:\"minecraft:banner\"}}");
        assertNull(rm.findCrafting(row(colored, item("red_banner")), null));
    }

    @Test
    void shulkerColoring_keepsTag() {
        ItemStack box = ItemTools.withCustomName(item("shulker_box"), "\"My Box\"");
        ItemStack out = craft(row(box, item("lime_dye")));
        assertEquals("minecraft:lime_shulker_box", name(out));
        assertEquals(box.tag(), out.tag());
        ItemStack again = craft(row(out, item("pink_dye")));
        assertEquals("minecraft:pink_shulker_box", name(again));
    }

    @Test
    void suspiciousStew_takesFlowerEffect() {
        ItemStack out = craft(grid(2, 2, item("red_mushroom"), item("brown_mushroom"), item("bowl"), item("poppy")));
        assertEquals("minecraft:suspicious_stew", name(out));
        assertEquals("[{EffectDuration:100,EffectId:16}]", TagItems.sorted(out.tag().get("Effects")), "양귀비: 야간 투시 5초");
    }

    @Test
    void tippedArrow_eightAroundLingeringPotion() {
        ItemStack potion = PotionItems.withPotion(item("lingering_potion"), "minecraft:swiftness");
        ItemStack a = item("arrow");
        ItemStack out = craft(grid(3, 3, a, a, a, a, potion, a, a, a, a));
        assertEquals("minecraft:tipped_arrow", name(out));
        assertEquals(8, out.count());
        assertEquals("{Potion:\"minecraft:swiftness\"}", TagItems.sorted(out.tag().nbt()));
    }

    @Test
    void decoratedPot_fourSherdsAndBricks() {
        ItemStack e = ItemStack.EMPTY, brick = item("brick");
        ItemStack out = craft(grid(3, 3, e, brick, e, item("angler_pottery_sherd"), e, brick, e, brick, e));
        assertEquals("minecraft:decorated_pot", name(out));
        assertEquals("{id:\"minecraft:decorated_pot\",sherds:[\"minecraft:brick\",\"minecraft:angler_pottery_sherd\",\"minecraft:brick\",\"minecraft:brick\"]}",
            TagItems.sorted(out.tag().get("BlockEntityTag")));
        // 벽돌 넷은 decorated_pot_simple 이 먼저 맞으므로 특수 레시피의 결과는 직접 만든다
        ItemStack bricks = new Recipe.Special("minecraft:crafting_decorated_pot", Recipe.CraftingCategory.MISC)
            .assemble(grid(3, 3, e, brick, e, brick, e, brick, e, brick, e), null);
        assertEquals("{id:\"minecraft:decorated_pot\",sherds:[\"minecraft:brick\",\"minecraft:brick\",\"minecraft:brick\",\"minecraft:brick\"]}",
            TagItems.sorted(bricks.tag().get("BlockEntityTag")));
        assertNull(rm.findCrafting(grid(3, 3, brick, brick, e, brick, e, brick, e, brick, e), null), "모서리에 벽돌이 있으면 장식 단지가 아니다");
    }

    @Test
    void specialRecipesDoNotUnlockInRecipeBook() {
        var e = rm.findCrafting(row(item("leather_chestplate"), item("red_dye")), null);
        assertTrue(e.isSpecial());
        var planks = rm.findCrafting(row(item("oak_log")), null);
        assertFalse(planks.isSpecial());
    }

    @Test
    void smithingTransform_baseTagReplacesResultTag() {
        var recipe = new Recipe.SmithingTransform(null, null, null,
                new Recipe.Result(org.domi.furnace.server.data.ResourceId.parse("minecraft:netherite_sword"), 1, org.domi.furnace.server.item.ItemTag.NONE));
        ItemStack base = ItemTools.withRepairCost(ItemTools.withDamage(item("diamond_sword"), 5), 3);
        ItemStack out = recipe.assemble(item("netherite_upgrade_smithing_template"), base, item("netherite_ingot"), rm.context(), null);
        assertEquals("minecraft:netherite_sword", name(out));
        assertEquals(base.tag(), out.tag(), "밑감의 태그가 통째로 옮겨 간다");
    }
}

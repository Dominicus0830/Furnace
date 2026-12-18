// ItemTooltip(바닐라 ItemStack.getTooltipLines) 대조: 기대 줄은 바닐라 1.21.1 서버 jar 의 getTooltipLines·addModifierTooltip·
// 컴포넌트 addToTooltip·Item.appendHoverText 재정의를 따라 손으로 적은 것.
package org.domi.furnace.server.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.domi.furnace.api.text.Content;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.TextDecoration;
import org.domi.furnace.server.entity.ItemStack;
import org.junit.jupiter.api.Test;

class ItemTooltipTest {

    private static final ItemTooltip.Flag NORMAL = new ItemTooltip.Flag(false, false);
    private static final ItemTooltip.Flag ADVANCED = new ItemTooltip.Flag(true, false);

    private static ItemStack stack(String item) { return new ItemStack(ItemContext.id("minecraft:item", item), 1, ComponentPatch.EMPTY); }

    private static List<Text> lines(ItemStack s, ItemTooltip.Flag f) { return ItemTooltip.lines(s, null, null, f); }

    private static String key(Text t) { return t.translationKey(); }

    private static List<Object> args(Text t) { return ((Content.Translatable) t.content()).args(); }

    @Test
    void swordShowsNameAndMainHandModifiers() {
        List<Text> l = lines(stack("minecraft:diamond_sword"), NORMAL);
        assertEquals(5, l.size(), l.toString());
        assertEquals("item.minecraft.diamond_sword", key(l.get(0).children().get(0)));
        assertEquals(NamedTextColor.WHITE, l.get(0).color());
        assertEquals(Text.empty(), l.get(1));
        assertEquals("item.modifiers.mainhand", key(l.get(2)));
        // 플레이어가 없으면 기본값을 더하지 않는다: 공격력 +6(파랑), 공격 속도 -2.4f → "2.4"(빨강)
        assertEquals("attribute.modifier.plus.0", key(l.get(3)));
        assertEquals("6", args(l.get(3)).get(0));
        assertEquals("attribute.name.generic.attack_damage", key((Text) args(l.get(3)).get(1)));
        assertEquals(NamedTextColor.BLUE, l.get(3).color());
        assertEquals("attribute.modifier.take.0", key(l.get(4)));
        assertEquals("2.4", args(l.get(4)).get(0));
        assertEquals(NamedTextColor.RED, l.get(4).color());
    }

    @Test
    void advancedAddsDurabilityIdAndComponentCount() {
        ItemStack s = ItemTools.withDamage(stack("minecraft:diamond_sword"), 10);
        List<Text> l = lines(s, ADVANCED);
        Text dur = l.get(l.size() - 3);
        assertEquals("item.durability", key(dur));
        assertEquals(List.of(1551, 1561), args(dur));
        assertEquals("minecraft:diamond_sword", l.get(l.size() - 2).literal());
        assertEquals(NamedTextColor.DARK_GRAY, l.get(l.size() - 2).color());
        assertEquals("item.components", key(l.get(l.size() - 1)));
        assertEquals(ItemPrototypes.defaults("minecraft:diamond_sword").size(), args(l.get(l.size() - 1)).get(0));
    }

    @Test
    void customNameLoreDyeAndHiddenParts() {
        ItemStack s = stack("minecraft:leather_helmet");
        s = ItemTools.with(s, "minecraft:custom_name", "{\"text\":\"Hat\"}");
        s = ItemTools.with(s, "minecraft:lore", List.of("{\"text\":\"one\"}", "{\"text\":\"two\",\"color\":\"red\"}"));
        s = ItemTools.with(s, "minecraft:dyed_color", Map.of("rgb", 0x112233));
        s = ItemTools.with(s, "minecraft:unbreakable", Map.of("show_in_tooltip", false));
        s = ItemTools.with(s, "minecraft:attribute_modifiers", Map.of("modifiers", List.of(), "show_in_tooltip", false));
        List<Text> l = lines(s, NORMAL);
        assertEquals(4, l.size(), l.toString());
        assertEquals("Hat", l.get(0).children().get(0).literal());
        assertTrue(l.get(0).hasDecoration(TextDecoration.ITALIC));
        assertEquals("item.dyed", key(l.get(1)));
        assertEquals(NamedTextColor.DARK_PURPLE, l.get(2).color());
        assertTrue(l.get(2).hasDecoration(TextDecoration.ITALIC));
        assertEquals(NamedTextColor.RED, l.get(3).color());   // 글 자신의 색이 이긴다
        assertEquals("#112233", args(lines(s, ADVANCED).get(1)).get(0));
        // hide_tooltip: 창작 보관함이 아니면 줄이 없다
        ItemStack hidden = ItemTools.with(s, "minecraft:hide_tooltip", Map.of());
        assertEquals(List.of(), lines(hidden, NORMAL));
        assertEquals(4, lines(hidden, new ItemTooltip.Flag(false, true)).size());
    }

    @Test
    void itemSpecificLines() {
        ItemStack book = ItemTools.with(stack("minecraft:written_book"), "minecraft:written_book_content",
                Map.of("title", "T", "author", "Ann", "generation", 1));
        List<Text> b = lines(book, NORMAL);
        assertEquals("book.byAuthor", key(b.get(1)));
        assertEquals("book.generation.1", key(b.get(2)));

        Map<String, Object> dirt = Map.of("id", "minecraft:dirt", "count", 32);
        ItemStack bundle = ItemTools.with(stack("minecraft:bundle"), "minecraft:bundle_contents", List.of(dirt));
        Text full = lines(bundle, NORMAL).get(1);
        assertEquals("item.minecraft.bundle.fullness", key(full));
        assertEquals(List.of(32, 64), args(full));

        List<Object> slots = new java.util.ArrayList<>();
        for (int i = 0; i < 7; i++) slots.add(Map.of("slot", i, "item", Map.of("id", "minecraft:stone", "count", i + 1)));
        List<Text> box = lines(ItemTools.with(stack("minecraft:shulker_box"), "minecraft:container", slots), NORMAL);
        assertEquals("container.shulkerBox.itemCount", key(box.get(1)));
        assertEquals(1, args(box.get(1)).get(1));
        assertEquals("container.shulkerBox.more", key(box.get(6)));
        assertEquals(List.of(2), args(box.get(6)));

        List<Text> pattern = lines(stack("minecraft:creeper_banner_pattern"), NORMAL);
        assertEquals("item.minecraft.creeper_banner_pattern.desc", key(pattern.get(1)));
        assertEquals(NamedTextColor.YELLOW, pattern.get(0).color());   // uncommon

        List<Text> horn = lines(ItemTools.with(stack("minecraft:goat_horn"), "minecraft:instrument", "minecraft:ponder_goat_horn"), NORMAL);
        assertEquals("instrument.minecraft.ponder_goat_horn", key(horn.get(1)));

        List<Text> pot = lines(ItemTools.with(stack("minecraft:decorated_pot"), "minecraft:pot_decorations",
                List.of("minecraft:brick", "minecraft:brick", "minecraft:brick", "minecraft:angler_pottery_sherd")), NORMAL);
        assertEquals(Text.empty(), pot.get(1));
        assertEquals("item.minecraft.angler_pottery_sherd", key(pot.get(2)));
        assertEquals("item.minecraft.brick", key(pot.get(5)));
    }

    @Test
    void canBreakListsBlockNames() {
        ItemStack s = ItemTools.with(stack("minecraft:diamond_pickaxe"), "minecraft:can_break",
                Map.of("predicates", List.of(Map.of("blocks", List.of("minecraft:stone", "minecraft:dirt")), Map.of("blocks", "minecraft:stone"))));
        s = ItemTools.with(s, "minecraft:attribute_modifiers", Map.of("modifiers", List.of(), "show_in_tooltip", false));
        List<Text> l = lines(s, NORMAL);
        assertEquals(5, l.size(), l.toString());
        assertEquals("item.canBreak", key(l.get(2)));
        assertEquals("block.minecraft.stone", key(l.get(3)));
        assertEquals(NamedTextColor.DARK_GRAY, l.get(3).color());
        assertEquals("block.minecraft.dirt", key(l.get(4)));
    }
}

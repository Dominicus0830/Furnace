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
        assertEquals("attribute.name.attack_damage", key((Text) args(l.get(3)).get(1)));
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
        s = ItemTools.with(s, "minecraft:custom_name", Map.of("text", "Hat"));
        s = ItemTools.with(s, "minecraft:lore", List.of(Map.of("text", "one"), Map.of("text", "two", "color", "red")));
        s = ItemTools.with(s, "minecraft:dyed_color", 0x112233);
        s = ItemTools.with(s, "minecraft:unbreakable", Map.of());
        s = ItemTools.with(s, "minecraft:tooltip_display", Map.of("hidden_components", List.of("minecraft:unbreakable", "minecraft:attribute_modifiers")));
        s = ItemTools.with(s, "minecraft:attribute_modifiers", List.of());
        List<Text> l = lines(s, NORMAL);
        assertEquals(4, l.size(), l.toString());
        assertEquals("Hat", l.get(0).children().get(0).literal());
        assertTrue(l.get(0).hasDecoration(TextDecoration.ITALIC));
        assertEquals("item.dyed", key(l.get(1)));
        assertEquals(NamedTextColor.DARK_PURPLE, l.get(2).color());
        assertTrue(l.get(2).hasDecoration(TextDecoration.ITALIC));
        assertEquals(NamedTextColor.RED, l.get(3).color());   // 글 자신의 색이 이긴다
        assertEquals("#112233", args(lines(s, ADVANCED).get(1)).get(0));
        // 통째로 숨김: 창작 보관함이 아니면 줄이 없다
        ItemStack hidden = ItemTools.with(s, "minecraft:tooltip_display", Map.of("hide_tooltip", true,
                "hidden_components", List.of("minecraft:unbreakable", "minecraft:attribute_modifiers")));
        assertEquals(List.of(), lines(hidden, NORMAL));
        assertEquals(1, lines(hidden, new ItemTooltip.Flag(false, true)).size(), "창작에서는 이름만");
    }

    @Test
    void itemSpecificLines() {
        ItemStack book = ItemTools.with(stack("minecraft:written_book"), "minecraft:written_book_content",
                Map.of("title", "T", "author", "Ann", "generation", 1));
        List<Text> b = lines(book, NORMAL);
        assertEquals("book.byAuthor", key(b.get(1)));
        assertEquals("book.generation.1", key(b.get(2)));

        List<Object> slots = new java.util.ArrayList<>();
        for (int i = 0; i < 7; i++) slots.add(Map.of("slot", i, "item", Map.of("id", "minecraft:stone", "count", i + 1)));
        List<Text> box = lines(ItemTools.with(stack("minecraft:shulker_box"), "minecraft:container", slots), NORMAL);
        assertEquals("item.container.item_count", key(box.get(1)));
        assertEquals(1, args(box.get(1)).get(1));
        assertEquals("item.container.more_items", key(box.get(6)));
        assertEquals(List.of(2), args(box.get(6)));

        List<Text> pattern = lines(stack("minecraft:creeper_banner_pattern"), NORMAL);
        assertEquals(1, pattern.size(), pattern.toString());   // 1.21.5 부터 무늬 설명 줄이 없다
        assertEquals(NamedTextColor.YELLOW, pattern.get(0).color());   // uncommon

        List<Text> horn = lines(ItemTools.with(stack("minecraft:goat_horn"), "minecraft:instrument", Map.of(
                "sound_event", "minecraft:item.goat_horn.sound.0", "use_duration", 7.0F, "range", 256.0F,
                "description", Map.of("translate", "instrument.minecraft.ponder_goat_horn"))), NORMAL);
        assertEquals("instrument.minecraft.ponder_goat_horn", key(horn.get(1)));
        assertEquals(NamedTextColor.GRAY, horn.get(1).color());

        List<Text> pot = lines(ItemTools.with(stack("minecraft:decorated_pot"), "minecraft:pot_decorations",
                List.of("minecraft:brick", "minecraft:brick", "minecraft:brick", "minecraft:angler_pottery_sherd")), NORMAL);
        assertEquals(Text.empty(), pot.get(1));
        assertEquals("item.minecraft.angler_pottery_sherd", key(pot.get(2)));
        assertEquals("item.minecraft.brick", key(pot.get(5)));
    }

    @Test
    void canBreakListsBlockNames() {
        ItemStack s = ItemTools.with(stack("minecraft:diamond_pickaxe"), "minecraft:can_break",
                List.of(Map.of("blocks", List.of("minecraft:stone", "minecraft:dirt")), Map.of("blocks", "minecraft:stone")));
        s = ItemTools.with(s, "minecraft:attribute_modifiers", List.of());
        s = ItemTools.with(s, "minecraft:tooltip_display", Map.of("hidden_components", List.of("minecraft:attribute_modifiers")));
        List<Text> l = lines(s, NORMAL);
        assertEquals(5, l.size(), l.toString());
        assertEquals("item.canBreak", key(l.get(2)));
        assertEquals("block.minecraft.stone", key(l.get(3)));
        assertEquals(NamedTextColor.DARK_GRAY, l.get(3).color());
        assertEquals("block.minecraft.dirt", key(l.get(4)));
    }
    @Test
    void potionEffectLines() {
        ItemStack strength = ItemTools.with(stack("minecraft:potion"), "minecraft:potion_contents", Map.of("potion", "minecraft:strong_strength"));
        List<Text> l = lines(strength, NORMAL);
        // 힘 II 1:30: potion.withDuration(potion.withAmplifier(effect, potency.1), "01:30"), 파랑 — 마셨을 때 공격력 +6
        Text e = l.get(1);
        assertEquals("potion.withDuration", key(e));
        assertEquals(NamedTextColor.BLUE, e.color());
        Text amp = (Text) args(e).get(0);
        assertEquals("potion.withAmplifier", key(amp));
        assertEquals("effect.minecraft.strength", key((Text) args(amp).get(0)));
        assertEquals("01:30", ((Text) args(e).get(1)).literal());
        assertEquals(Text.empty(), l.get(2));
        assertEquals("potion.whenDrank", key(l.get(3)));
        assertEquals("attribute.modifier.plus.0", key(l.get(4)));
        assertEquals("6", args(l.get(4)).get(0));
        // 물약 화살은 지속 1/8, 효과 없는 물약은 "효과 없음"
        Text arrow = lines(ItemTools.with(stack("minecraft:tipped_arrow"), "minecraft:potion_contents", Map.of("potion", "minecraft:strong_strength")), NORMAL).get(1);
        assertEquals("00:11", ((Text) args(arrow).get(1)).literal());
        assertEquals("effect.none", key(lines(stack("minecraft:potion"), NORMAL).get(1)));
        // 불길한 병: 흉조 100분 → "01:40:00"
        Text omen = lines(stack("minecraft:ominous_bottle"), NORMAL).get(1);
        assertEquals("01:40:00", ((Text) args(omen).get(1)).literal());
        // 수상한 스튜는 창작 표시에서만
        ItemStack stew = ItemTools.with(stack("minecraft:suspicious_stew"), "minecraft:suspicious_stew_effects", List.of(Map.of("id", "minecraft:night_vision", "duration", 100)));
        assertEquals(1, lines(stew, NORMAL).size());
        assertEquals("potion.withDuration", key(lines(stew, new ItemTooltip.Flag(false, true)).get(1)));
    }

    @Test
    void fireworkAndCrossbowLines() {
        Map<String, Object> boom = Map.of("shape", "star", "colors", List.of(11743532, 123), "has_trail", true);
        ItemStack rocket = ItemTools.with(stack("minecraft:firework_rocket"), "minecraft:fireworks", Map.of("flight_duration", 2, "explosions", List.of(boom)));
        List<Text> l = lines(rocket, NORMAL);
        assertEquals("item.minecraft.firework_rocket.flight", key(l.get(1)));
        assertEquals("item.minecraft.firework_rocket.single_star", key(l.get(2)));
        assertEquals("  ", l.get(3).literal());
        Text colors = l.get(3).children().get(0);
        assertEquals("item.minecraft.firework_star.red", key(colors.children().get(0)));
        assertEquals("item.minecraft.firework_star.custom_color", key(colors.children().get(2)));
        assertEquals("item.minecraft.firework_star.trail", key(l.get(4).children().get(0)));

        ItemStack bow = ItemTools.with(stack("minecraft:crossbow"), "minecraft:charged_projectiles",
                List.of(Map.of("id", "minecraft:firework_rocket", "count", 1, "components", Map.of("minecraft:fireworks", Map.of("flight_duration", 1)))));
        List<Text> b = lines(bow, ADVANCED);
        assertEquals("item.minecraft.crossbow.projectile.single", key(b.get(1)));
        assertEquals("  ", b.get(2).literal());
        assertEquals(NamedTextColor.GRAY, b.get(2).color());
    }

    @Test
    void mapSpawnerBucketAndTemplateLines() {
        ItemStack map = ItemTools.with(stack("minecraft:filled_map"), "minecraft:map_id", 7);
        assertEquals("filled_map.unknown", key(lines(map, NORMAL).get(1)));
        assertEquals("filled_map.unknown", key(lines(map, ADVANCED).get(1)));   // 지도 데이터 없음(Paper TooltipContext.of)
        ItemTooltip.Context ctx = new ItemTooltip.Context(null, 20.0F, id -> new ItemTooltip.MapState(true, 2));
        List<Text> m = ItemTooltip.lines(map, ctx, null, ADVANCED);
        assertEquals("filled_map.id", key(m.get(1)));
        assertEquals("filled_map.locked", key(m.get(2)));
        assertEquals(List.of(4), args(m.get(3)));

        List<Text> sp = lines(stack("minecraft:spawner"), NORMAL);
        assertEquals("block.minecraft.spawner.desc1", key(sp.get(2)));
        var data = new org.domi.furnace.server.net.io.nbt.NbtCompound();
        var spawn = new org.domi.furnace.server.net.io.nbt.NbtCompound();
        var entity = new org.domi.furnace.server.net.io.nbt.NbtCompound();
        entity.putString("id", "minecraft:zombie");
        spawn.put("entity", entity);
        data.put("SpawnData", spawn);
        data.putString("id", "minecraft:mob_spawner");
        assertEquals("entity.minecraft.zombie", key(lines(ItemTools.with(stack("minecraft:spawner"), "minecraft:block_entity_data", data), NORMAL).get(1)));

        ItemStack fish = ItemTools.with(stack("minecraft:tropical_fish_bucket"), "minecraft:tropical_fish/pattern", "flopper");
        fish = ItemTools.with(fish, "minecraft:tropical_fish/base_color", "gray");
        fish = ItemTools.with(fish, "minecraft:tropical_fish/pattern_color", "gray");   // 미리 정해진 1번
        assertEquals("entity.minecraft.tropical_fish.predefined.1", key(lines(fish, NORMAL).get(1)));
        fish = ItemTools.with(fish, "minecraft:tropical_fish/pattern", "kob");
        fish = ItemTools.with(fish, "minecraft:tropical_fish/base_color", "red");
        fish = ItemTools.with(fish, "minecraft:tropical_fish/pattern_color", "yellow");   // 미리 정해진 것이 아님
        List<Text> f2 = lines(fish, NORMAL);
        assertEquals("entity.minecraft.tropical_fish.type.kob", key(f2.get(1)));
        assertEquals("color.minecraft.red", key(f2.get(2)));
        assertEquals("color.minecraft.yellow", key(f2.get(2).children().get(1)));

        List<Text> t = lines(stack("minecraft:coast_armor_trim_smithing_template"), NORMAL);
        assertEquals("item.minecraft.smithing_template", key(t.get(1)));
        assertEquals("item.minecraft.smithing_template.armor_trim.ingredients", key(t.get(6).children().get(0)));
    }

    /** 1.21.3 부터 흉조의 병·수상한 스튜 줄은 아이템이 아니라 컴포넌트가 낸다(부서지지 않음 다음). */
    @Test
    void ominousAmplifierAndStewEffectsComeFromComponents() {
        List<Text> bottle = lines(stack("minecraft:ominous_bottle"), NORMAL);
        assertEquals("potion.withDuration", key(bottle.get(1)));
        List<Text> stone = lines(ItemTools.with(stack("minecraft:stone"), "minecraft:ominous_bottle_amplifier", 0), NORMAL);
        assertEquals(bottle.subList(1, bottle.size()), stone.subList(1, stone.size()));
        ItemStack stew = ItemTools.with(stack("minecraft:stone"), "minecraft:suspicious_stew_effects", List.of(Map.of("id", "minecraft:poison", "duration", 100)));
        assertEquals(1, lines(stew, NORMAL).size(), "크리에이티브에서만");
        assertEquals("potion.withDuration", key(lines(stew, new ItemTooltip.Flag(false, true)).get(1)));
    }
}

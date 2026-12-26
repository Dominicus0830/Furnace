// ItemTooltip(바닐라 ItemStack.getTooltipLines) 대조: 기대 줄은 바닐라 1.20.1 서버 jar 의 getTooltipLines·
// Item.appendHoverText 재정의를 따라 손으로 적은 것. 월드·창작 표시가 필요 없는 줄은 ItemStackOracleTest 가 바닐라 출력과 통째로 견준다.
package org.domi.furnace.server.item;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.domi.furnace.api.text.Content;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.entity.ItemStack;
import org.junit.jupiter.api.Test;

class ItemTooltipTest {

    private static final ItemTooltip.Flag NORMAL = new ItemTooltip.Flag(false, false);
    private static final ItemTooltip.Flag ADVANCED = new ItemTooltip.Flag(true, false);

    private static ItemStack stack(String item) { return new ItemStack(ItemContext.id("minecraft:item", item), 1); }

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
    void advancedAddsDurabilityIdAndTagCount() {
        ItemStack s = ItemTools.withDamage(stack("minecraft:diamond_sword"), 10);
        List<Text> l = lines(s, ADVANCED);
        Text dur = l.get(l.size() - 3);
        assertEquals("item.durability", key(dur));
        assertEquals(List.of(1551, 1561), args(dur));
        assertEquals("minecraft:diamond_sword", l.get(l.size() - 2).literal());
        assertEquals(NamedTextColor.DARK_GRAY, l.get(l.size() - 2).color());
        assertEquals("item.nbt_tags", key(l.get(l.size() - 1)));
        assertEquals(List.of(1), args(l.get(l.size() - 1)));
    }

    @Test
    void stewEffectsShowOnlyInCreative() {
        ItemStack stew = TagItems.with(stack("minecraft:suspicious_stew"), "{Effects:[{EffectId:16,EffectDuration:100}]}");
        assertEquals(1, lines(stew, NORMAL).size());
        assertEquals("potion.withDuration", key(lines(stew, new ItemTooltip.Flag(false, true)).get(1)));
    }

    @Test
    void mapLinesReadTheMapState() {
        ItemStack map = org.domi.furnace.server.map.MapItems.withMapId(stack("minecraft:filled_map"), 7);
        assertEquals("#7", lines(map, NORMAL).get(1).literal());
        assertEquals("filled_map.unknown", key(lines(map, ADVANCED).get(1)));   // 지도 데이터 없음
        ItemTooltip.Context ctx = new ItemTooltip.Context(id -> new ItemTooltip.MapState(true, 2));
        assertEquals("filled_map.locked", key(ItemTooltip.lines(map, ctx, null, NORMAL).get(2)));
        List<Text> m = ItemTooltip.lines(map, ctx, null, ADVANCED);
        assertEquals("filled_map.locked", key(m.get(1)));
        assertEquals("filled_map.id", key(m.get(2)));
        assertEquals("filled_map.scale", key(m.get(3)));
        assertEquals(List.of(4), args(m.get(3)));
        assertEquals("filled_map.level", key(m.get(4)));
        assertEquals(List.of(2, 4), args(m.get(4)));
    }
}

package org.domi.furnace.server.item;

import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.command.arguments.ItemArgument;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.domi.furnace.server.entity.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 바닐라 아이템 이름(ItemStack.getHoverName·getDisplayName, Item.getName·getDescriptionId 재정의). */
class ItemNamesTest {

    @BeforeEach
    void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
        ItemContext.installTags(org.domi.furnace.server.net.registry.TagSet.load("registries/tags-" + GameVersion.RESOURCE_TAG + ".txt"));
    }

    private static ItemStack item(String s) throws Exception {
        return ItemArgument.item().parse(new StringReader(s)).createItemStack(1, false);
    }

    private static String nameKey(String s) throws Exception { return ItemNames.name(item(s)).translationKey(); }

    @Test
    void nameFollowsStack() throws Exception {
        assertEquals("item.minecraft.diamond", nameKey("diamond"));
        assertEquals("block.minecraft.stone", nameKey("stone"));
        assertEquals("block.minecraft.air", ItemNames.name(ItemStack.EMPTY).translationKey());
        assertEquals("item.minecraft.potion.effect.empty", nameKey("potion"));
        assertEquals("item.minecraft.potion.effect.swiftness", nameKey("potion[potion_contents={potion:'minecraft:strong_swiftness'}]"));
        assertEquals("item.minecraft.lingering_potion.effect.water", nameKey("lingering_potion[potion_contents='minecraft:water']"));
        assertEquals("item.minecraft.tipped_arrow.effect.night_vision", nameKey("tipped_arrow[potion_contents={potion:'minecraft:long_night_vision'}]"));
        assertEquals("item.minecraft.lodestone_compass", nameKey("compass[lodestone_tracker={tracked:false}]"));
        assertEquals("item.minecraft.compass", nameKey("compass"));
        assertEquals("item.minecraft.shield.blue", nameKey("shield[base_color=blue]"));
    }

    /** 1.21.3: 물약 이름은 custom_name 이 먼저이고 potion_contents 를 지우면 기본 이름이다. item_name 은 특별한 이름보다 뒤다. */
    @Test
    void potionAndItemNameComponents() throws Exception {
        assertEquals("item.minecraft.potion.effect.brew", nameKey("potion[potion_contents={potion:'minecraft:water',custom_name:'brew'}]"));
        assertEquals("item.minecraft.potion", nameKey("potion[!potion_contents]"));
        assertEquals("item.minecraft.potion.effect.water", nameKey("potion[potion_contents='minecraft:water',item_name='\"X\"']"));
        assertEquals("X", ItemNames.name(item("stone[item_name='\"X\"']")).literal());
        assertEquals(Text.empty(), ItemNames.name(item("stone[!item_name]")));
    }

    @Test
    void namesOfHeadsAndBooks() throws Exception {
        assertEquals("block.minecraft.player_head.named", nameKey("player_head[profile={name:'Dana'}]"));
        assertEquals("block.minecraft.player_head", nameKey("player_head"));
        assertEquals("Diary", ItemNames.hoverName(item("written_book[written_book_content={title:'Diary',author:'x'}]")).literal());
        assertEquals("Diary", ItemNames.hoverName(item("stone[written_book_content={title:'Diary',author:'x'}]")).literal(), "어느 아이템이든 책 제목");
        assertEquals("item.minecraft.written_book", ItemNames.hoverName(item("written_book[written_book_content={title:'  ',author:'x'}]")).translationKey(),
                "빈칸 제목은 기본 이름");
    }

    @Test
    void displayNameWrapsAndColors() throws Exception {
        Text d = ItemNames.displayName(item("diamond_sword[enchantments={levels:{'minecraft:sharpness':1}}]"));
        assertEquals("chat.square_brackets", d.translationKey());
        assertEquals(NamedTextColor.AQUA, d.style().color(), "마법 부여된 흔한 아이템은 희귀(하늘색)");
        assertEquals("rare", ItemNames.rarity(item("diamond_sword[enchantments={levels:{'minecraft:sharpness':1}}]")));
        assertEquals("rare", ItemNames.rarity(item("enchanted_golden_apple")));
        assertEquals("epic", ItemNames.rarity(item("mace")));
        assertNull(ItemNames.displayName(ItemStack.EMPTY).style().hoverEvent(), "빈 스택은 호버 없음");
    }
}

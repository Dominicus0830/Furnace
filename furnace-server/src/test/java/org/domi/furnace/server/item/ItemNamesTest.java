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

    @Test
    void descriptionIdFollowsStack() throws Exception {
        assertEquals("item.minecraft.diamond", ItemNames.descriptionId(item("diamond")));
        assertEquals("block.minecraft.stone", ItemNames.descriptionId(item("stone")));
        assertEquals("block.minecraft.air", ItemNames.descriptionId(ItemStack.EMPTY));
        assertEquals("item.minecraft.potion.effect.empty", ItemNames.descriptionId(item("potion")));
        assertEquals("item.minecraft.potion.effect.swiftness", ItemNames.descriptionId(item("potion[potion_contents={potion:'minecraft:strong_swiftness'}]")));
        assertEquals("item.minecraft.lingering_potion.effect.water", ItemNames.descriptionId(item("lingering_potion[potion_contents='minecraft:water']")));
        assertEquals("item.minecraft.tipped_arrow.effect.night_vision",
                ItemNames.descriptionId(item("tipped_arrow[potion_contents={potion:'minecraft:long_night_vision'}]")));
        assertEquals("item.minecraft.lodestone_compass", ItemNames.descriptionId(item("compass[lodestone_tracker={tracked:false}]")));
        assertEquals("item.minecraft.compass", ItemNames.descriptionId(item("compass")));
        assertEquals("item.minecraft.shield.blue", ItemNames.descriptionId(item("shield[base_color=blue]")));
    }

    @Test
    void namesOfHeadsAndBooks() throws Exception {
        Text head = ItemNames.name(item("player_head[profile={name:'Dana'}]"));
        assertEquals("block.minecraft.player_head.named", head.translationKey());
        assertEquals("block.minecraft.player_head", ItemNames.name(item("player_head")).translationKey());
        Text book = ItemNames.name(item("written_book[written_book_content={title:'Diary',author:'x'}]"));
        assertEquals("Diary", book.literal());
        assertEquals("item.minecraft.written_book", ItemNames.name(item("written_book[written_book_content={title:'  ',author:'x'}]")).translationKey(),
                "빈칸 제목은 기본 이름");
        assertEquals("item.minecraft.potion.effect.water", ItemNames.hoverName(item("potion[potion_contents='minecraft:water']")).translationKey());
    }

    @Test
    void displayNameWrapsAndColors() throws Exception {
        Text d = ItemNames.displayName(item("diamond_sword[enchantments={levels:{'minecraft:sharpness':1}}]"));
        assertEquals("chat.square_brackets", d.translationKey());
        assertEquals(NamedTextColor.AQUA, d.style().color(), "마법 부여된 흔한 아이템은 희귀(하늘색)");
        assertEquals("rare", ItemNames.rarity(item("diamond_sword[enchantments={levels:{'minecraft:sharpness':1}}]")));
        assertEquals("epic", ItemNames.rarity(item("enchanted_golden_apple")));
        assertNull(ItemNames.displayName(ItemStack.EMPTY).style().hoverEvent(), "빈 스택은 호버 없음");
    }
}

// 바닐라 아이템 이름: ItemStack.getHoverName·getDisplayName·getRarity, Item.getName(stack) 과 그 재정의
// (PlayerHeadItem·CompassItem·PotionItem·TippedArrowItem·ShieldItem).
package org.domi.furnace.server.item;

import java.util.Map;
import org.domi.furnace.api.text.HoverEvent;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.TextColor;
import org.domi.furnace.api.text.TextDecoration;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.entity.ItemStack;

@VanillaPort({
        "net.minecraft.world.item.ItemStack",
        "net.minecraft.world.item.Item",
        "net.minecraft.world.item.PlayerHeadItem",
        "net.minecraft.world.item.WrittenBookItem",
        "net.minecraft.world.item.CompassItem",
        "net.minecraft.world.item.PotionItem",
        "net.minecraft.world.item.TippedArrowItem",
        "net.minecraft.world.item.ShieldItem",
        "net.minecraft.world.item.alchemy.Potion"})
public final class ItemNames {
    private ItemNames() {}

    /** ItemStack.getHoverName: custom_name, 없으면 책 제목(written_book_content 의 빈칸 아닌 제목), 없으면 getItemName. */
    public static Text hoverName(ItemStack s) {
        Object custom = ItemTools.component(s, "minecraft:custom_name");
        if (custom != null) return Codecs.text(custom);
        if (ItemTools.component(s, "minecraft:written_book_content") instanceof Map<?, ?> book) {
            Object t = book.get("title");
            Object raw = t instanceof Map<?, ?> f ? f.get("raw") : t;   // Filterable: 글자 하나 또는 {raw, filtered}
            if (raw instanceof String title && !title.isBlank()) return Text.text(title);
        }
        return name(s);
    }

    /** ItemStack.getDisplayName: [이름] — 이름이 붙었으면 기울임, 희귀도 색, show_item 호버. */
    public static Text displayName(ItemStack s) {
        Text inner = Text.empty().append(hoverName(s));
        if (ItemTools.component(s, "minecraft:custom_name") != null) inner = inner.decorate(TextDecoration.ITALIC);
        Text out = Text.translatable("chat.square_brackets", inner);
        if (!s.isEmpty()) {
            String comps = s.patch().isEmpty() ? null : Snbt.write(s.patch().toNbt());
            out = out.color(rarityColor(s)).hoverEvent(new HoverEvent.ShowItem(ItemTools.itemName(s), s.count(), comps));
        }
        return out;
    }

    /**
     * ItemStack.getItemName(Item.getName(stack)): 이름 있는 머리·자석석 나침반·물약(potion_contents 가 있을 때)·바탕색 방패는 스택에 따라 다르고
     * 그 밖은 item_name 컴포넌트(아이템마다 기본값이 있다, 지웠으면 빈 글자).
     */
    public static Text name(ItemStack s) {
        String item = ItemTools.itemName(s);
        switch (item) {
            case "minecraft:player_head" -> {
                Object p = ItemTools.component(s, "minecraft:profile");
                Object n = p instanceof Map<?, ?> m ? m.get("name") : p;
                if (n instanceof String name) return Text.translatable(descriptionId(item) + ".named", Text.text(name));
            }
            case "minecraft:compass" -> {
                if (ItemTools.component(s, "minecraft:lodestone_tracker") != null) return Text.translatable("item.minecraft.lodestone_compass");
            }
            case "minecraft:potion", "minecraft:splash_potion", "minecraft:lingering_potion", "minecraft:tipped_arrow" -> {
                Object contents = ItemTools.component(s, "minecraft:potion_contents");
                if (contents != null) return Text.translatable(descriptionId(item) + ".effect." + potionName(contents));
            }
            case "minecraft:shield" -> {
                if (ItemTools.component(s, "minecraft:base_color") instanceof String color) return Text.translatable(descriptionId(item) + "." + color);
            }
            default -> {}
        }
        if (s == null || s.isEmpty()) return Text.translatable(descriptionId(item));   // AirItem.getName
        Object name = ItemTools.component(s, "minecraft:item_name");
        return name == null ? Text.empty() : Codecs.text(name);
    }

    /** Item.getDescriptionId: 아이템 기본 번역 키. */
    static String descriptionId(String item) {
        return org.domi.furnace.server.recipe.RecipeManager.descriptionId(ResourceId.parse(item));
    }

    /**
     * PotionContents.getName 이 접두 뒤에 붙이는 이름: custom_name, 없으면 물약의 name, 물약이 없으면 empty. 물약 46가지의 name 은 레지스트리 경로에서
     * long_·strong_ 을 뗀 것이다(Potions 등록 대조).
     */
    private static String potionName(Object contents) {
        if (contents instanceof Map<?, ?> c && c.get("custom_name") instanceof String custom) return custom;
        Object id = contents instanceof Map<?, ?> m ? m.get("potion") : contents;
        if (!(id instanceof String s) || s.isEmpty()) return "empty";
        String path = s.indexOf(':') < 0 ? s : s.substring(s.indexOf(':') + 1);
        if (path.startsWith("long_")) return path.substring(5);
        if (path.startsWith("strong_")) return path.substring(7);
        return path;
    }

    /** ItemStack.getRarity: 인챈트가 있으면 common·uncommon → rare, rare → epic. 이름은 rarity 컴포넌트 값(common·uncommon·rare·epic). */
    public static String rarity(ItemStack s) {
        String r = ItemTools.component(s, "minecraft:rarity") instanceof String str ? str : "common";
        if (!EnchantTools.levels(s, EnchantTools.ENCHANTMENTS).isEmpty()) {
            r = switch (r) {
                case "common", "uncommon" -> "rare";
                case "rare" -> "epic";
                default -> r;
            };
        }
        return r;
    }

    /** Rarity 의 글 색. */
    public static TextColor rarityColor(ItemStack s) {
        return switch (rarity(s)) {
            case "uncommon" -> NamedTextColor.YELLOW;
            case "rare" -> NamedTextColor.AQUA;
            case "epic" -> NamedTextColor.LIGHT_PURPLE;
            default -> NamedTextColor.WHITE;
        };
    }
}

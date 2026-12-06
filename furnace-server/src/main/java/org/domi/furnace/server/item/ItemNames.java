// 바닐라 아이템 이름: ItemStack.getHoverName·getDisplayName·getRarity, Item.getName(stack)·getDescriptionId(stack) 와 그 재정의
// (PlayerHeadItem·WrittenBookItem 의 getName, CompassItem·PotionItem·TippedArrowItem·ShieldItem 의 getDescriptionId).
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

    /** ItemStack.getHoverName: custom_name, 없으면 item_name, 없으면 Item.getName(stack). */
    public static Text hoverName(ItemStack s) {
        Object custom = ItemTools.component(s, "minecraft:custom_name");
        if (custom instanceof String str) return FlatText.parse(str);
        Object name = ItemTools.component(s, "minecraft:item_name");
        if (name instanceof String str) return FlatText.parse(str);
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

    /** Item.getName(stack): 이름 있는 플레이어 머리는 "block.minecraft.player_head.named"(이름), 제목 있는 다 쓴 책은 제목 글자, 그 밖은 번역 키. */
    public static Text name(ItemStack s) {
        String item = ItemTools.itemName(s);
        switch (item) {
            case "minecraft:player_head" -> {
                Object p = ItemTools.component(s, "minecraft:profile");
                Object n = p instanceof Map<?, ?> m ? m.get("name") : p;
                if (n instanceof String name) return Text.translatable(baseDescriptionId(item) + ".named", Text.text(name));
            }
            case "minecraft:written_book" -> {
                if (ItemTools.component(s, "minecraft:written_book_content") instanceof Map<?, ?> book) {
                    Object t = book.get("title");
                    Object raw = t instanceof Map<?, ?> f ? f.get("raw") : t;   // Filterable: 글자 하나 또는 {raw, filtered}
                    if (raw instanceof String title && !title.isBlank()) return Text.text(title);
                }
            }
            default -> {}
        }
        return Text.translatable(descriptionId(s));
    }

    /** Item.getDescriptionId(stack): 자석 나침반·물약·물약 화살·바탕색 방패는 스택에 따라 다르고 그 밖은 아이템 기본 키. */
    public static String descriptionId(ItemStack s) {
        String item = ItemTools.itemName(s);
        String base = baseDescriptionId(item);
        switch (item) {
            case "minecraft:compass" -> {
                if (ItemTools.component(s, "minecraft:lodestone_tracker") != null) return "item.minecraft.lodestone_compass";
            }
            case "minecraft:potion", "minecraft:splash_potion", "minecraft:lingering_potion", "minecraft:tipped_arrow" -> {
                return base + ".effect." + potionName(ItemTools.component(s, "minecraft:potion_contents"));
            }
            case "minecraft:shield" -> {
                if (ItemTools.component(s, "minecraft:base_color") instanceof String color) return base + "." + color;
            }
            default -> {}
        }
        return base;
    }

    private static String baseDescriptionId(String item) {
        return org.domi.furnace.server.recipe.RecipeManager.descriptionId(ResourceId.parse(item));
    }

    /**
     * Potion.getName 의 이름: 물약에 기본 이름이 있으면 그것, 없으면 레지스트리 경로. 1.21.1 물약 46가지의 기본 이름은 경로에서 long_·strong_ 을 뗀
     * 것이다(Potions 등록 대조). 물약이 없으면 empty.
     */
    private static String potionName(Object contents) {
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

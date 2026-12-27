// 바닐라 아이템 이름: ItemStack.getHoverName·getDisplayName·getRarity, Item.getName(stack)·getDescriptionId(stack) 와 그 재정의
// (PlayerHeadItem·WrittenBookItem 의 getName, CompassItem·PotionItem·TippedArrowItem·ShieldItem 의 getDescriptionId).
package org.domi.furnace.server.item;

import org.domi.furnace.api.text.HoverEvent;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.TextColor;
import org.domi.furnace.api.text.TextDecoration;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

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

    /** ItemStack.getHoverName: 붙인 이름(읽을 수 있을 때), 없으면 Item.getName(stack). */
    public static Text hoverName(ItemStack s) {
        String custom = ItemTools.customName(s);
        if (custom != null) {
            try {
                Text t = FlatText.parse(custom);
                if (t != null) return t;
            } catch (RuntimeException e) {
                // 읽을 수 없는 이름은 없는 것으로 본다(바닐라는 이때 display.Name 을 지운다)
            }
        }
        return name(s);
    }

    /** 이름이 붙은 것으로 보이는가: 바닐라는 못 읽는 이름을 처음 읽을 때 지우므로 그런 이름은 없는 것과 같다. */
    public static boolean showsCustomName(ItemStack s) {
        String custom = ItemTools.customName(s);
        if (custom == null) return false;
        try {
            return FlatText.parse(custom) != null;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** ItemStack.getDisplayName: [이름] — 이름이 붙었으면 기울임, 희귀도 색, show_item 호버. */
    public static Text displayName(ItemStack s) {
        Text inner = Text.empty().append(hoverName(s));
        if (showsCustomName(s)) inner = inner.decorate(TextDecoration.ITALIC);
        Text out = Text.translatable("chat.square_brackets", inner);
        if (!s.isEmpty()) {
            if (ItemTools.hasCustomName(s) && !showsCustomName(s)) s = s.edit(t -> ItemTools.element(t, "display").remove("Name"));   // 바닐라는 못 읽는 이름을 지운 태그를 싣는다
            out = out.color(rarityColor(s))
                    .hoverEvent(new HoverEvent.ShowItem(ItemTools.itemName(s), s.count(), s.tag().present() ? s.tag().toString() : null));
        }
        return out;
    }

    /** Item.getName(stack): 주인 있는 플레이어 머리는 "block.minecraft.player_head.named"(이름), 제목 있는 다 쓴 책은 제목 글자, 그 밖은 번역 키. */
    public static Text name(ItemStack s) {
        String item = ItemTools.itemName(s);
        switch (item) {
            case "minecraft:player_head" -> {
                Object owner = s.tag().get("SkullOwner");
                Object n = owner instanceof NbtCompound c ? c.tags().get("Name") : owner;
                if (n instanceof String name) return Text.translatable(baseDescriptionId(item) + ".named", name);
            }
            case "minecraft:written_book" -> {
                String title = s.tag().getString("title");
                if (!title.isEmpty()) return Text.text(title);
            }
            default -> {}
        }
        return Text.translatable(descriptionId(s));
    }

    /** Item.getDescriptionId(stack): 자석석 나침반·물약·물약 화살·바탕색 방패는 스택에 따라 다르고 그 밖은 아이템 기본 키. */
    public static String descriptionId(ItemStack s) {
        String item = ItemTools.itemName(s);
        String base = baseDescriptionId(item);
        return switch (item) {
            case "minecraft:compass" -> isLodestoneCompass(s) ? "item.minecraft.lodestone_compass" : base;
            case "minecraft:potion", "minecraft:splash_potion", "minecraft:lingering_potion", "minecraft:tipped_arrow" ->
                    base + ".effect." + PotionItems.shortName(PotionItems.potion(s));
            case "minecraft:shield" -> {
                NbtCompound be = ItemTools.blockEntityTag(s);
                yield be == null ? base : base + "." + dyeName(be.getInt("Base"));
            }
            default -> base;
        };
    }

    /** CompassItem.isLodestoneCompass. */
    public static boolean isLodestoneCompass(ItemStack s) { return s.tag().contains("LodestoneDimension") || s.tag().contains("LodestonePos"); }

    /** DyeColor.byId(id).getName(): 범위 밖은 하양. */
    public static String dyeName(int id) {
        String[] c = org.domi.furnace.server.block.entity.SignText.COLORS;
        return id < 0 || id >= c.length ? c[0] : c[id];
    }

    private static String baseDescriptionId(String item) {
        if (item.startsWith("minecraft:") && item.endsWith("_smithing_template")) return "item.minecraft.smithing_template";   // SmithingTemplateItem.DESCRIPTION_ID
        return org.domi.furnace.server.recipe.RecipeManager.descriptionId(ResourceId.parse(item));
    }

    /** ItemStack.getRarity: 인챈트가 있으면 common·uncommon → rare, rare → epic. */
    public static String rarity(ItemStack s) {
        String r = ItemProps.of(s).rarity();
        if (!ItemTools.isEnchanted(s)) return r;
        return switch (r) {
            case "common", "uncommon" -> "rare";
            case "rare" -> "epic";
            default -> r;
        };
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

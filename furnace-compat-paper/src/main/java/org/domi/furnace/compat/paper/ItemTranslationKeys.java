package org.domi.furnace.compat.paper;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.bukkit.Material;
import org.domi.furnace.api.item.ItemTag;

/**
 * 바닐라 Item.getDescriptionId(stack) — 스택에 따라 번역 키가 바뀌는 아이템: 자석 나침반(CompassItem: 태그에 LodestoneDimension 이나 LodestonePos 가 있으면
 * item.minecraft.lodestone_compass), 물약·투척·잔류 물약(PotionItem)과 물약 화살(TippedArrowItem: 키 + ".effect." + Potion.getName),
 * 그림이 있는 방패(ShieldItem: BlockEntityTag 가 있으면 키 + "." + 바탕색). 그 밖은 아이템 기본 키다.
 * Bukkit {@code ItemStack#getTranslationKey}(Paper CraftMagicNumbers)와 NMS shim {@code Item#getDescriptionId(ItemStack)} 가 함께 쓴다.
 */
public final class ItemTranslationKeys {
    private ItemTranslationKeys() {}

    /** 바닐라 DyeColor 의 번호 순 이름. */
    private static final String[] DYES = {"white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue",
            "brown", "green", "red", "black"};

    /**
     * @param item 아이템 키(minecraft:potion)
     * @param base 그 아이템의 기본 번역 키(Item.getDescriptionId())
     * @param tag 스택의 태그(없으면 null). 고치지 않는다
     */
    public static String forStack(String item, String base, CompoundTag tag) {
        switch (item) {
            case "minecraft:compass" -> {
                if (tag != null && (tag.contains("LodestoneDimension") || tag.contains("LodestonePos"))) return "item.minecraft.lodestone_compass";
            }
            case "minecraft:potion", "minecraft:splash_potion", "minecraft:lingering_potion", "minecraft:tipped_arrow" -> {
                return base + ".effect." + potionName(tag == null ? "" : tag.getString("Potion"));
            }
            case "minecraft:shield" -> {
                if (tag == null || !tag.contains("BlockEntityTag", Tag.TAG_COMPOUND)) return base;
                int color = tag.getCompound("BlockEntityTag").getInt("Base");
                return base + "." + DYES[color < 0 || color >= DYES.length ? 0 : color];
            }
            default -> {}
        }
        return base;
    }

    /** 바닐라 Item.getDescriptionId(). 아이템이 아니면 null. 블록 아이템은 블록 키인데 밀·네더 사마귀는 아이템 키고, 대장장이 틀은 모두 한 키다. */
    public static String item(Material m) {
        if (!m.isItem()) return null;
        String name = m.getKey().getKey();
        if (name.endsWith("_smithing_template")) return "item.minecraft.smithing_template";
        boolean block = m.isBlock() && m != Material.WHEAT && m != Material.NETHER_WART;
        return (block ? "block.minecraft." : "item.minecraft.") + name;
    }

    /** 바닐라 Block.getDescriptionId(). 블록이 아니면 null. 벽에 붙은 횃불·표지판·머리·현수막은 세운 것과 키가 같다(벽 산호만 제 키). */
    public static String block(Material m) {
        if (!m.isBlock()) return null;
        String name = m.getKey().getKey();
        if (name.equals("wall_torch")) name = "torch";
        else if (!name.endsWith("_wall_fan")) name = name.replace("_wall_", "_");
        return "block.minecraft." + name;
    }

    /** Bukkit 스택의 번역 키(Paper CraftMagicNumbers#getTranslationKey(ItemStack) = Item.getDescriptionId(stack)). */
    public static String of(org.domi.furnace.api.item.ItemStack s) {
        String type = s.isEmpty() ? "minecraft:air" : s.type();
        String base = CompatItems.unlisted(type) ? "item." + type.replace(':', '.') : CompatItems.material(type).getItemTranslationKey();
        if (base == null) base = Material.AIR.getItemTranslationKey();   // 아이템이 아닌 종류는 NMS 복사에서 공기가 된다
        ItemTag tag = s.tag();
        return forStack(type, base, tag.present() ? ItemTags.read(tag) : null);
    }

    /** 바닐라 Potion.getName 의 이름: 등록된 물약의 경로에서 long_·strong_ 을 뗀 것(Potions 등록 대조). 없거나 모르는 물약이면 empty. */
    private static String potionName(String id) {
        if (id.isEmpty()) return "empty";
        String key = id.indexOf(':') < 0 ? "minecraft:" + id : id.startsWith(":") ? "minecraft" + id : id;
        if (!Compat.furnace().gameRegistries().builtIn("minecraft:potion").contains(key)) return "empty";
        String path = key.substring(key.indexOf(':') + 1);
        if (path.startsWith("long_")) return path.substring(5);
        if (path.startsWith("strong_")) return path.substring(7);
        return path;
    }
}

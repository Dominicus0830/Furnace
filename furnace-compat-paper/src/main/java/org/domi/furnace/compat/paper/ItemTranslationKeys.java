package org.domi.furnace.compat.paper;

import java.util.function.Function;
import org.bukkit.Material;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.Snbt;

/**
 * 바닐라 Item.getDescriptionId(stack) — 스택에 따라 번역 키가 바뀌는 아이템(1.21.1 jar 에서 그 메서드를 재정의한 클래스 넷):
 * 자석 나침반(CompassItem: lodestone_tracker 가 있으면 item.minecraft.lodestone_compass), 물약·투척·잔류 물약(PotionItem)과 물약 화살
 * (TippedArrowItem: 키 + ".effect." + Potion.getName), 바탕색이 있는 방패(ShieldItem: 키 + "." + 색). 그 밖은 아이템 기본 키다.
 * Bukkit {@code ItemStack#getTranslationKey}(Paper CraftMagicNumbers)와 NMS shim {@code Item#getDescriptionId(ItemStack)} 가 함께 쓴다.
 */
public final class ItemTranslationKeys {
    private ItemTranslationKeys() {}

    /**
     * @param item 아이템 키(minecraft:potion)
     * @param base 그 아이템의 기본 번역 키(Item.getDescriptionId())
     * @param rawComponent 컴포넌트 이름 → 스택의 값(SNBT, 없으면 null)
     */
    public static String forStack(String item, String base, Function<String, String> rawComponent) {
        switch (item) {
            case "minecraft:compass" -> {
                if (rawComponent.apply("minecraft:lodestone_tracker") != null) return "item.minecraft.lodestone_compass";
            }
            case "minecraft:potion", "minecraft:splash_potion", "minecraft:lingering_potion", "minecraft:tipped_arrow" -> {
                return base + ".effect." + potionName(rawComponent.apply("minecraft:potion_contents"));
            }
            case "minecraft:shield" -> {
                String color = rawComponent.apply("minecraft:base_color");
                if (color != null && Snbt.parse(color) instanceof String c) return base + "." + c;
            }
            default -> {}
        }
        return base;
    }

    /** Bukkit 스택의 번역 키(Paper CraftMagicNumbers#getTranslationKey(ItemStack) = Item.getDescriptionId(stack)). */
    public static String of(org.domi.furnace.api.item.ItemStack s) {
        String type = s.isEmpty() ? "minecraft:air" : s.type();
        String base = CompatItems.unlisted(type) ? "item." + type.replace(':', '.') : CompatItems.material(type).getItemTranslationKey();
        if (base == null) base = Material.AIR.getItemTranslationKey();   // 아이템이 아닌 종류는 NMS 복사에서 공기가 된다
        return forStack(type, base, id -> s.components().get(id));
    }

    /**
     * 바닐라 Potion.getName 의 이름: 물약에 기본 이름이 있으면 그것, 없으면 레지스트리 경로. 1.21.1 물약 46가지의 기본 이름은 경로에서 long_·strong_ 을
     * 뗀 것이다(Potions 등록 대조). 물약이 없으면 empty.
     */
    static String potionName(String contentsSnbt) {
        if (contentsSnbt == null) return "empty";
        Object v = Snbt.parse(contentsSnbt);
        Object id = v instanceof NbtCompound c ? (c.contains("potion") ? c.getString("potion") : null) : v;
        if (!(id instanceof String s) || s.isEmpty()) return "empty";
        String path = s.indexOf(':') < 0 ? s : s.substring(s.indexOf(':') + 1);
        if (path.startsWith("long_")) return path.substring(5);
        if (path.startsWith("strong_")) return path.substring(7);
        return path;
    }
}

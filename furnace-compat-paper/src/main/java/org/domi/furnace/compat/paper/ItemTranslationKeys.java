package org.domi.furnace.compat.paper;

import org.bukkit.Material;

/**
 * Bukkit 스택의 번역 키(Paper CraftMagicNumbers#getTranslationKey(ItemStack)). 1.21.2 부터 스택에 따라 바뀌지 않는다 — 아이템의 번역 키다
 * (물약·방패처럼 스택에 따라 다른 이름은 {@code Item#getName(ItemStack)}).
 */
public final class ItemTranslationKeys {
    private ItemTranslationKeys() {}

    public static String of(org.domi.furnace.api.item.ItemStack s) {
        String type = s.isEmpty() ? "minecraft:air" : s.type();
        String base = CompatItems.unlisted(type) ? "item." + type.replace(':', '.') : CompatItems.material(type).getItemTranslationKey();
        return base == null ? Material.AIR.getItemTranslationKey() : base;   // 아이템이 아닌 종류는 NMS 복사에서 공기가 된다
    }
}

package org.bukkit.inventory;

import org.bukkit.Keyed;
import org.bukkit.Material;

/**
 * 아이템 종류(Paper 1.21.1 ItemType). 호환 계층은 레지스트리 키·태그 API(RegistryKey.ITEM, ItemTypeKeys)가 쓰는 만큼만 둔다:
 * 키와 대응하는 {@link Material}. 상수(ItemType.STONE …)·아이템 속성 메서드는 없다 — 그 필드를 읽는 플러그인은 NoSuchFieldError 로 그 자리에서 멈춘다.
 */
public interface ItemType extends Keyed {

    /** 대응하는 재료. */
    Material asMaterial();

    /** Paper: 이 월드에서 기능 플래그로 켜져 있는가. */
    default boolean isEnabledByFeature(org.bukkit.World world) { return org.bukkit.Bukkit.getDataPackManager().isEnabledByFeature(this, world); }

    /** Paper: 이 종류의 기본 속성 수정자(모든 칸) — 원형 attribute_modifiers, 비었으면 코드 기본값(방어구). 불변. */
    com.google.common.collect.Multimap<org.bukkit.attribute.Attribute, org.bukkit.attribute.AttributeModifier> getDefaultAttributeModifiers();

    /** Paper: 그 칸에 드는 기본 속성 수정자. 불변. */
    com.google.common.collect.Multimap<org.bukkit.attribute.Attribute, org.bukkit.attribute.AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot);

    /** Paper: 개수 1 아이템. */
    default ItemStack createItemStack() { return createItemStack(1); }

    /** Paper: 개수 지정 아이템. */
    default ItemStack createItemStack(int amount) { return new ItemStack(asMaterial(), amount); }

    /** Paper: 짝 블록이 있나(블록 아이템). */
    default boolean hasBlockType() { return asMaterial().isBlock(); }

    /** Paper: 짝 블록 종류. 없으면 IllegalStateException. */
    default org.bukkit.block.BlockType getBlockType() {
        if (!hasBlockType()) throw new IllegalStateException("The item type " + getKey() + " has no corresponding block type");
        return asMaterial().asBlockType();
    }

    /** Paper: 기본 rarity 컴포넌트(없으면 COMMON). */
    default ItemRarity getItemRarity() {
        String r = org.domi.furnace.compat.paper.Compat.furnace().gameRegistries().defaultItemRarity(getKey().toString());
        return r == null ? ItemRarity.COMMON : ItemRarity.valueOf(r.toUpperCase(java.util.Locale.ROOT));
    }
}

package org.bukkit.inventory;

import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.Translatable;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * 아이템 종류(Paper 1.21.1 ItemType). 호환 계층은 레지스트리 키·태그 API(RegistryKey.ITEM, ItemTypeKeys)가 쓰는 만큼만 둔다:
 * 키와 대응하는 {@link Material}. 상수(ItemType.STONE …)는 없다 — 그 필드를 읽는 플러그인은 NoSuchFieldError 로 그 자리에서 멈춘다.
 */
public interface ItemType extends Keyed, Translatable, net.kyori.adventure.translation.Translatable, io.papermc.paper.world.flag.FeatureDependant {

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

    /** Paper: 아이템 메타의 형을 아는 종류로 본다. */
    Typed<ItemMeta> typed();

    /** Paper: 이 종류의 메타가 그 형이면 그 형으로, 아니면 IllegalArgumentException. */
    <M extends ItemMeta> Typed<M> typed(Class<M> itemMetaType);

    /** Paper: 이 종류의 메타 인터페이스(머리면 SkullMeta). 공기는 UnsupportedOperationException. */
    Class<? extends ItemMeta> getItemMetaClass();

    default int getMaxStackSize() { return asMaterial().getMaxStackSize(); }

    default short getMaxDurability() { return asMaterial().getMaxDurability(); }

    default boolean isEdible() { return asMaterial().isEdible(); }

    default boolean isRecord() { return asMaterial().isRecord(); }

    default boolean isFuel() { return asMaterial().isFuel(); }

    default boolean isCompostable() { return asMaterial().isCompostable(); }

    default float getCompostChance() { return asMaterial().getCompostChance(); }

    /** Paper: 제작에 쓰면 남는 아이템 종류. 없으면 null. */
    default ItemType getCraftingRemainingItem() {
        Material left = asMaterial().getCraftingRemainingItem();
        return left == null ? null : left.asItemType();
    }

    /** Paper 도 갈래를 나누지 않고 늘 건축 블록이다. */
    default CreativeCategory getCreativeCategory() { return CreativeCategory.BUILDING_BLOCKS; }

    @Override
    default String getTranslationKey() { return asMaterial().getItemTranslationKey(); }

    @Override
    default String translationKey() { return getTranslationKey(); }

    /** 아이템 메타의 형을 아는 아이템 종류. */
    interface Typed<M extends ItemMeta> extends ItemType {

        @Override
        Class<M> getItemMetaClass();

        /** 메타를 consumer 로 고친 개수 1 아이템. */
        ItemStack createItemStack(java.util.function.Consumer<? super M> metaConfigurator);

        /** 메타를 consumer 로 고친 아이템. */
        ItemStack createItemStack(int amount, java.util.function.Consumer<? super M> metaConfigurator);
    }
}

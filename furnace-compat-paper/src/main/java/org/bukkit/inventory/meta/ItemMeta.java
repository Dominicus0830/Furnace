package org.bukkit.inventory.meta;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.configuration.serialization.ConfigurationSerializable;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.persistence.PersistentDataHolder;

/**
 * 아이템 데이터(이름·설명·마법 부여·표시 항목·영속 데이터). Bukkit 처럼 사본이다 — ItemStack#getItemMeta 가 사본을 주고,
 * 바꾼 뒤 ItemStack#setItemMeta 로 돌려놓아야 아이템에 반영된다.
 * 이름·설명은 § 서식 문자열이다. 이름·설명이 없으면 get 은 null 을 돌려준다.
 * ConfigurationSerializable 이라 설정 파일·객체 스트림에 저장된다(별칭 "ItemMeta", 맵 모양은 Paper 1.21.1 을 따른다).
 */
public interface ItemMeta extends Cloneable, ConfigurationSerializable, PersistentDataHolder {

    boolean hasDisplayName();

    String getDisplayName();

    void setDisplayName(String name);

    /** 기본 아이템 이름(minecraft:item_name). */
    boolean hasItemName();

    String getItemName();

    void setItemName(String name);

    boolean hasLore();

    List<String> getLore();

    void setLore(List<String> lore);

    // ---- Adventure·BungeeCord 판(Paper — 같은 칸)

    net.kyori.adventure.text.Component displayName();

    void displayName(net.kyori.adventure.text.Component displayName);

    net.kyori.adventure.text.Component itemName();

    void itemName(net.kyori.adventure.text.Component name);

    List<net.kyori.adventure.text.Component> lore();

    void lore(List<? extends net.kyori.adventure.text.Component> lore);

    @Deprecated
    net.md_5.bungee.api.chat.BaseComponent[] getDisplayNameComponent();

    @Deprecated
    void setDisplayNameComponent(net.md_5.bungee.api.chat.BaseComponent[] component);

    @Deprecated
    List<net.md_5.bungee.api.chat.BaseComponent[]> getLoreComponents();

    @Deprecated
    void setLoreComponents(List<net.md_5.bungee.api.chat.BaseComponent[]> lore);

    boolean hasCustomModelData();

    int getCustomModelData();

    void setCustomModelData(Integer data);

    org.bukkit.inventory.meta.components.CustomModelDataComponent getCustomModelDataComponent();

    void setCustomModelDataComponent(org.bukkit.inventory.meta.components.CustomModelDataComponent customModelData);

    boolean hasEnchants();

    boolean hasEnchant(Enchantment ench);

    int getEnchantLevel(Enchantment ench);

    Map<Enchantment, Integer> getEnchants();

    /**
     * 최대 레벨 검사는 하지 않는다(서버가 최대 레벨을 알려 주지 않는다): ignoreLevelRestriction 이 거짓이어도 1~255 이면 넣는다.
     * 바뀌었으면 true.
     */
    boolean addEnchant(Enchantment ench, int level, boolean ignoreLevelRestriction);

    boolean removeEnchant(Enchantment ench);

    void addItemFlags(ItemFlag... flags);

    void removeItemFlags(ItemFlag... flags);

    Set<ItemFlag> getItemFlags();

    boolean hasItemFlag(ItemFlag flag);

    boolean isUnbreakable();

    void setUnbreakable(boolean unbreakable);

    boolean isFireResistant();

    void setFireResistant(boolean fireResistant);

    boolean isHideTooltip();

    void setHideTooltip(boolean hideTooltip);

    boolean hasEnchantmentGlintOverride();

    /** 없으면 IllegalStateException(Bukkit 과 같다) — hasEnchantmentGlintOverride 로 먼저 본다. */
    Boolean getEnchantmentGlintOverride();

    void setEnchantmentGlintOverride(Boolean override);

    // ---- 1.21.1 Paper 의 나머지 멤버

    @Deprecated
    boolean hasLocalizedName();

    @Deprecated
    String getLocalizedName();

    @Deprecated
    void setLocalizedName(String name);

    void removeEnchantments();

    boolean hasConflictingEnchant(Enchantment ench);

    boolean hasMaxStackSize();

    int getMaxStackSize();

    void setMaxStackSize(Integer max);

    boolean hasRarity();

    org.bukkit.inventory.ItemRarity getRarity();

    void setRarity(org.bukkit.inventory.ItemRarity rarity);

    boolean hasFood();

    org.bukkit.inventory.meta.components.FoodComponent getFood();

    void setFood(org.bukkit.inventory.meta.components.FoodComponent food);

    // ---- 1.21.2+ 컴포넌트

    boolean hasEnchantable();

    int getEnchantable();

    void setEnchantable(Integer enchantable);

    boolean hasTooltipStyle();

    org.bukkit.NamespacedKey getTooltipStyle();

    void setTooltipStyle(org.bukkit.NamespacedKey tooltipStyle);

    boolean hasItemModel();

    org.bukkit.NamespacedKey getItemModel();

    void setItemModel(org.bukkit.NamespacedKey itemModel);

    boolean isGlider();

    void setGlider(boolean glider);

    boolean hasDamageResistant();

    org.bukkit.Tag<org.bukkit.damage.DamageType> getDamageResistant();

    void setDamageResistant(org.bukkit.Tag<org.bukkit.damage.DamageType> tag);

    boolean hasUseRemainder();

    org.bukkit.inventory.ItemStack getUseRemainder();

    void setUseRemainder(org.bukkit.inventory.ItemStack remainder);

    boolean hasUseCooldown();

    org.bukkit.inventory.meta.components.UseCooldownComponent getUseCooldown();

    void setUseCooldown(org.bukkit.inventory.meta.components.UseCooldownComponent cooldown);

    boolean hasEquippable();

    org.bukkit.inventory.meta.components.EquippableComponent getEquippable();

    void setEquippable(org.bukkit.inventory.meta.components.EquippableComponent equippable);

    boolean hasTool();

    org.bukkit.inventory.meta.components.ToolComponent getTool();

    void setTool(org.bukkit.inventory.meta.components.ToolComponent tool);

    boolean hasAttributeModifiers();

    com.google.common.collect.Multimap<org.bukkit.attribute.Attribute, org.bukkit.attribute.AttributeModifier> getAttributeModifiers();

    com.google.common.collect.Multimap<org.bukkit.attribute.Attribute, org.bukkit.attribute.AttributeModifier> getAttributeModifiers(org.bukkit.inventory.EquipmentSlot slot);

    java.util.Collection<org.bukkit.attribute.AttributeModifier> getAttributeModifiers(org.bukkit.attribute.Attribute attribute);

    boolean addAttributeModifier(org.bukkit.attribute.Attribute attribute, org.bukkit.attribute.AttributeModifier modifier);

    void setAttributeModifiers(com.google.common.collect.Multimap<org.bukkit.attribute.Attribute, org.bukkit.attribute.AttributeModifier> attributeModifiers);

    boolean removeAttributeModifier(org.bukkit.attribute.Attribute attribute);

    boolean removeAttributeModifier(org.bukkit.inventory.EquipmentSlot slot);

    boolean removeAttributeModifier(org.bukkit.attribute.Attribute attribute, org.bukkit.attribute.AttributeModifier modifier);

    /** 컴포넌트 문자열 {@code [키=값,…]}. */
    String getAsComponentString();

    @Deprecated
    String getAsString();

    // ---- 모험 모드 블록 목록(can_break·can_place_on)

    boolean hasDestroyableKeys();

    Set<com.destroystokyo.paper.Namespaced> getDestroyableKeys();

    void setDestroyableKeys(java.util.Collection<com.destroystokyo.paper.Namespaced> canDestroy);

    boolean hasPlaceableKeys();

    Set<com.destroystokyo.paper.Namespaced> getPlaceableKeys();

    void setPlaceableKeys(java.util.Collection<com.destroystokyo.paper.Namespaced> canPlaceOn);

    @Deprecated
    Set<org.bukkit.Material> getCanDestroy();

    @Deprecated
    void setCanDestroy(Set<org.bukkit.Material> canDestroy);

    @Deprecated
    Set<org.bukkit.Material> getCanPlaceOn();

    @Deprecated
    void setCanPlaceOn(Set<org.bukkit.Material> canPlaceOn);

    @Deprecated
    void setVersion(int version);

    ItemMeta clone();

    /** 옛 영속 데이터 통로({@link #getPersistentDataContainer} 와 같은 내용). */
    @Deprecated
    default org.bukkit.inventory.meta.tags.CustomItemTagContainer getCustomTagContainer() {
        return new org.bukkit.craftbukkit.inventory.tags.DeprecatedCustomTagContainer(getPersistentDataContainer());
    }

    net.kyori.adventure.text.Component customName();

    void customName(net.kyori.adventure.text.Component customName);

    boolean hasCustomName();
}

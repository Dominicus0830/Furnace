package org.domi.furnace.compat.paper;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemType;

/** 호환 계층의 아이템 종류(Paper CraftItemType 자리 — CraftBukkit 이름·모양은 따르지 않는다): 재료 하나에 대응하는 아이템 종류. */
public final class CompatItemType implements ItemType {

    private final Material material;

    public CompatItemType(final Material material) { this.material = material; }

    @Override
    public NamespacedKey getKey() { return this.material.getKey(); }

    @Override
    public Material asMaterial() { return this.material; }

    @Override
    public com.google.common.collect.Multimap<org.bukkit.attribute.Attribute, org.bukkit.attribute.AttributeModifier> getDefaultAttributeModifiers() {
        return CompatItemAttributes.defaults(this.material, null);
    }

    @Override
    public com.google.common.collect.Multimap<org.bukkit.attribute.Attribute, org.bukkit.attribute.AttributeModifier> getDefaultAttributeModifiers(
            final org.bukkit.inventory.EquipmentSlot slot) {
        return CompatItemAttributes.defaults(this.material, slot);
    }

    @Override
    public boolean equals(final Object o) { return o instanceof CompatItemType t && t.material == this.material; }

    @Override
    public int hashCode() { return this.material.hashCode(); }

    @Override
    public String toString() { return "CompatItemType{" + this.getKey() + "}"; }
}

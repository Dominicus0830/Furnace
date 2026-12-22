package org.bukkit.craftbukkit.inventory;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.util.CraftMagicNumbers;
import org.bukkit.craftbukkit.util.Handleable;
import org.bukkit.inventory.ItemType;
import org.domi.furnace.compat.paper.CompatItemAttributes;

/** 아이템 종류(Paper 와 같은 이름): 재료 하나에 대응하는 아이템 종류와, NMS 아이템과 Bukkit 재료·종류를 오가는 정적 다리. */
public final class CraftItemType implements ItemType, Handleable<net.minecraft.world.item.Item> {

    private final Material material;

    public CraftItemType(final Material material) { this.material = material; }

    public static Material minecraftToBukkit(net.minecraft.world.item.Item item) { return CraftMagicNumbers.getMaterial(item); }

    public static net.minecraft.world.item.Item bukkitToMinecraft(Material material) { return CraftMagicNumbers.getItem(material); }

    public static ItemType minecraftToBukkitNew(net.minecraft.world.item.Item item) {
        return org.bukkit.Registry.ITEM.get(minecraftToBukkit(java.util.Objects.requireNonNull(item, "item")).getKey());
    }

    public static net.minecraft.world.item.Item bukkitToMinecraftNew(ItemType type) { return ((CraftItemType) type).getHandle(); }

    @Override
    public net.minecraft.world.item.Item getHandle() { return bukkitToMinecraft(this.material); }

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
    public boolean equals(final Object o) { return o instanceof CraftItemType t && t.material == this.material; }

    @Override
    public int hashCode() { return this.material.hashCode(); }

    @Override
    public String toString() { return "CraftItemType{" + this.getKey() + "}"; }
}

package org.bukkit.craftbukkit.inventory;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemType;

/** Paper CraftItemType 자리: 재료 하나에 대응하는 아이템 종류. */
public final class CraftItemType implements ItemType {

    private final Material material;

    public CraftItemType(final Material material) { this.material = material; }

    @Override
    public NamespacedKey getKey() { return this.material.getKey(); }

    @Override
    public Material asMaterial() { return this.material; }

    @Override
    public boolean equals(final Object o) { return o instanceof CraftItemType t && t.material == this.material; }

    @Override
    public int hashCode() { return this.material.hashCode(); }

    @Override
    public String toString() { return "CraftItemType{" + this.getKey() + "}"; }
}

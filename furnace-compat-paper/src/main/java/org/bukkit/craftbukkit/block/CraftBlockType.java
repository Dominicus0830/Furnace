package org.bukkit.craftbukkit.block;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.BlockType;

/** Paper CraftBlockType 자리: 재료 하나에 대응하는 블록 종류. */
public final class CraftBlockType implements BlockType {

    private final Material material;

    public CraftBlockType(final Material material) { this.material = material; }

    @Override
    public NamespacedKey getKey() { return this.material.getKey(); }

    @Override
    public Material asMaterial() { return this.material; }

    @Override
    public boolean equals(final Object o) { return o instanceof CraftBlockType t && t.material == this.material; }

    @Override
    public int hashCode() { return this.material.hashCode(); }

    @Override
    public String toString() { return "CraftBlockType{" + this.getKey() + "}"; }
}

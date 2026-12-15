package org.domi.furnace.compat.paper;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.BlockType;

/** 호환 계층의 블록 종류(Paper CraftBlockType 자리 — CraftBukkit 이름·모양은 따르지 않는다): 재료 하나에 대응하는 블록 종류. */
public final class CompatBlockType implements BlockType {

    private final Material material;

    public CompatBlockType(final Material material) { this.material = material; }

    @Override
    public NamespacedKey getKey() { return this.material.getKey(); }

    @Override
    public Material asMaterial() { return this.material; }

    @Override
    public boolean equals(final Object o) { return o instanceof CompatBlockType t && t.material == this.material; }

    @Override
    public int hashCode() { return this.material.hashCode(); }

    @Override
    public String toString() { return "CompatBlockType{" + this.getKey() + "}"; }
}

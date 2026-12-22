package org.bukkit.craftbukkit.block;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.BlockType;
import org.bukkit.craftbukkit.util.CraftMagicNumbers;
import org.bukkit.craftbukkit.util.Handleable;

/** 블록 종류(Paper 와 같은 이름): 재료 하나에 대응하는 블록 종류와, NMS 블록과 Bukkit 재료·종류를 오가는 정적 다리. */
public final class CraftBlockType implements BlockType, Handleable<net.minecraft.world.level.block.Block> {

    private final Material material;

    public CraftBlockType(final Material material) { this.material = material; }

    public static Material minecraftToBukkit(net.minecraft.world.level.block.Block block) { return CraftMagicNumbers.getMaterial(block); }

    public static net.minecraft.world.level.block.Block bukkitToMinecraft(Material material) { return CraftMagicNumbers.getBlock(material); }

    public static BlockType minecraftToBukkitNew(net.minecraft.world.level.block.Block block) {
        return org.bukkit.Registry.BLOCK.get(minecraftToBukkit(java.util.Objects.requireNonNull(block, "block")).getKey());
    }

    public static net.minecraft.world.level.block.Block bukkitToMinecraftNew(BlockType type) { return ((CraftBlockType) type).getHandle(); }

    @Override
    public net.minecraft.world.level.block.Block getHandle() { return bukkitToMinecraft(this.material); }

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

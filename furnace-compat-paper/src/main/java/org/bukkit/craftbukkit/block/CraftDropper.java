package org.bukkit.craftbukkit.block;

/** 블록 엔티티 dropper 의 블록 상태(Paper CraftDropper 이름). */
public class CraftDropper extends org.bukkit.craftbukkit.block.CraftLootable implements org.bukkit.block.Dropper {

    public CraftDropper(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    @Override
    public void drop() {
        if (getBlock().getType() != org.bukkit.Material.DROPPER) return;
        org.domi.furnace.compat.CompatInternals.get().chunks().dispenseNow(((org.bukkit.craftbukkit.CraftWorld) getWorld()).furnaceHandle(), getX(), getY(), getZ());
    }
}

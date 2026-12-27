package org.bukkit.craftbukkit.block;

/** 블록 엔티티 dispenser 의 블록 상태(Paper CraftDispenser 이름). */
public class CraftDispenser extends org.bukkit.craftbukkit.block.CraftLootable implements org.bukkit.block.Dispenser {

    public CraftDispenser(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    @Override
    public org.bukkit.projectiles.BlockProjectileSource getBlockProjectileSource() {
        var block = getBlock();
        return block.getType() == org.bukkit.Material.DISPENSER ? new org.bukkit.craftbukkit.projectiles.CraftBlockProjectileSource(block) : null;
    }

    @Override
    public boolean dispense() {
        if (getBlock().getType() != org.bukkit.Material.DISPENSER) return false;
        return org.domi.furnace.compat.CompatInternals.get().chunks().dispenseNow(((org.bukkit.craftbukkit.CraftWorld) getWorld()).furnaceHandle(), getX(), getY(), getZ());
    }
}

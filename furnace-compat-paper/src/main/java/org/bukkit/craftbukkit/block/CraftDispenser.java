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
    public boolean dispense() { throw new org.domi.furnace.compat.paper.UnsupportedFeature("Dispenser#dispense", "the server has no call that fires a dispenser"); }
}

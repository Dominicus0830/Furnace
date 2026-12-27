package org.bukkit.craftbukkit.block;

/** 블록 엔티티 sculk_shrieker 의 블록 상태(Paper CraftSculkShrieker 이름). */
public class CraftSculkShrieker extends org.bukkit.craftbukkit.block.CraftBlockEntityState implements org.bukkit.block.SculkShrieker {

    public CraftSculkShrieker(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    @Override
    public int getWarningLevel() { return snapshotNbt().getInt("warning_level"); }

    @Override
    public void setWarningLevel(int level) { snapshotNbt().putInt("warning_level", level); }

    @Override
    public void tryShriek(org.bukkit.entity.Player player) {
        requirePlaced();
        org.domi.furnace.compat.CompatInternals.get().chunks().tryShriekNow(((org.bukkit.craftbukkit.CraftWorld) getWorld()).furnaceHandle(), getX(), getY(), getZ(),
                player == null ? null : ((org.bukkit.craftbukkit.entity.CraftPlayer) player).furnaceHandle());
    }
}

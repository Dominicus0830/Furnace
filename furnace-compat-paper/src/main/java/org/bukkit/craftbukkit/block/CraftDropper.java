// 생성됨: tools/compat/gen-bukkit-block-state-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.block;

/** 블록 엔티티 dropper 의 블록 상태(Paper CraftDropper 이름). */
public class CraftDropper extends org.bukkit.craftbukkit.block.CraftLootable implements org.bukkit.block.Dropper {

    public CraftDropper(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftDropper(org.bukkit.World world, net.minecraft.world.level.block.entity.DropperBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }

    @Override
    public void drop() {
        if (getBlock().getType() != org.bukkit.Material.DROPPER) return;
        org.domi.furnace.compat.CompatInternals.get().chunks().dispenseNow(((org.bukkit.craftbukkit.CraftWorld) getWorld()).furnaceHandle(), getX(), getY(), getZ());
    }
}

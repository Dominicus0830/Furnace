package org.bukkit.craftbukkit.block;

/** 블록 엔티티 hopper 의 블록 상태(Paper CraftHopper 이름). */
public class CraftHopper extends org.bukkit.craftbukkit.block.CraftLootable implements org.bukkit.block.Hopper {

    /** 바닐라 HopperBlockEntity.cooldownTime: 저장 TransferCooldown, 없으면 -1. */
    private int transferCooldown;

    public CraftHopper(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) {
        super(dimension, pos, data);
        this.transferCooldown = snapshotNbt().contains("TransferCooldown") ? snapshotNbt().getInt("TransferCooldown") : -1;
    }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftHopper(org.bukkit.World world, net.minecraft.world.level.block.entity.HopperBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }

    @Override
    protected void applyToSnapshot() {
        super.applyToSnapshot();
        snapshotNbt().putInt("TransferCooldown", transferCooldown);
    }

}

package org.bukkit.craftbukkit.block;

/** 블록 엔티티 shulker_box 의 블록 상태(Paper CraftShulkerBox 이름). */
public class CraftShulkerBox extends org.bukkit.craftbukkit.block.CraftLootable implements org.bukkit.block.ShulkerBox {

    public CraftShulkerBox(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftShulkerBox(org.bukkit.World world, net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }

    /** Paper CraftShulkerBox.getColor: 블록의 색(shulker_box 는 null). */
    @Override
    public org.bukkit.DyeColor getColor() {
        String n = getType().name();
        if (n.equals("SHULKER_BOX")) return null;
        return org.bukkit.DyeColor.valueOf(n.substring(0, n.length() - "_SHULKER_BOX".length()));
    }
}

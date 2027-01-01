// 생성됨: tools/compat/gen-bukkit-block-state-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.block;

/** 블록 엔티티 piston 의 블록 상태(Paper CraftMovingPiston 이름). */
public class CraftMovingPiston extends org.bukkit.craftbukkit.block.CraftBlockEntityState implements io.papermc.paper.block.MovingPiston {

    public CraftMovingPiston(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftMovingPiston(org.bukkit.World world, net.minecraft.world.level.block.piston.PistonMovingBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }

    @Override
    public org.bukkit.block.data.BlockData getMovingBlock() {
        var state = snapshotNbt().getCompound("blockState");
        String name = state.getString("Name");
        if (name.isEmpty()) return org.bukkit.Bukkit.createBlockData(org.bukkit.Material.AIR);
        var props = state.getCompound("Properties");
        var out = new java.util.StringJoiner(",", "[", "]").setEmptyValue("");
        for (String k : props.keys()) out.add(k + "=" + props.getString(k));
        return org.bukkit.Bukkit.createBlockData(name + out);
    }

    @Override
    public org.bukkit.block.BlockFace getDirection() {
        return switch (snapshotNbt().getInt("facing")) {   // Direction.from3DDataValue
            case 1 -> org.bukkit.block.BlockFace.UP;
            case 2 -> org.bukkit.block.BlockFace.NORTH;
            case 3 -> org.bukkit.block.BlockFace.SOUTH;
            case 4 -> org.bukkit.block.BlockFace.WEST;
            case 5 -> org.bukkit.block.BlockFace.EAST;
            default -> org.bukkit.block.BlockFace.DOWN;
        };
    }

    @Override
    public boolean isExtending() { return snapshotNbt().getBoolean("extending"); }

    @Override
    public boolean isPistonHead() { return snapshotNbt().getBoolean("source"); }
}

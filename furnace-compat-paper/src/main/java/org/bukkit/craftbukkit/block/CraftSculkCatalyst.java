// 생성됨: tools/compat/gen-bukkit-block-state-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.block;

/** 블록 엔티티 sculk_catalyst 의 블록 상태(Paper CraftSculkCatalyst 이름). */
public class CraftSculkCatalyst extends org.bukkit.craftbukkit.block.CraftBlockEntityState implements org.bukkit.block.SculkCatalyst {

    public CraftSculkCatalyst(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftSculkCatalyst(org.bukkit.World world, net.minecraft.world.level.block.entity.SculkCatalystBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }

    @Override
    public void bloom(org.bukkit.block.Block block, int charge) {
        java.util.Objects.requireNonNull(block, "block");
        bloom(block.getX(), block.getY(), block.getZ(), charge);
    }

    @Override
    public void bloom(io.papermc.paper.math.Position position, int charge) {
        java.util.Objects.requireNonNull(position, "position");
        bloom(position.blockX(), position.blockY(), position.blockZ(), charge);
    }

    private void bloom(int cx, int cy, int cz, int charge) {
        requirePlaced();
        org.domi.furnace.compat.CompatInternals.get().chunks().bloomNow(((org.bukkit.craftbukkit.CraftWorld) getWorld()).furnaceHandle(), getX(), getY(), getZ(), cx, cy, cz, charge);
    }
}

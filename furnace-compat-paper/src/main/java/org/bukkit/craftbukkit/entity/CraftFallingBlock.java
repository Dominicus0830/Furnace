package org.bukkit.craftbukkit.entity;

import com.google.common.base.Preconditions;
import org.domi.furnace.compat.paper.EntityStates;

/** FALLING_BLOCK 의 감싸개(Paper CraftFallingBlock 이름·상위). */
public class CraftFallingBlock extends org.bukkit.craftbukkit.entity.CraftEntity implements org.bukkit.entity.FallingBlock {

    private static final Class<org.domi.furnace.api.entity.ObjectState> O = org.domi.furnace.api.entity.ObjectState.class;

    public CraftFallingBlock(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftFallingBlock(server, entity)}. */
    public CraftFallingBlock(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.item.FallingBlockEntity entity) { super(server, entity); }

    @Override
    public org.bukkit.Material getMaterial() { return getBlockData().getMaterial(); }

    @Override
    public org.bukkit.block.data.BlockData getBlockData() {
        return org.domi.furnace.compat.paper.CompatBlockData.of(EntityStates.read(furnaceHandle(), O, org.domi.furnace.api.entity.ObjectState::fallingBlock, null, "FallingBlock#getBlockData"));
    }

    @Override
    public void setBlockData(org.bukkit.block.data.BlockData blockData) {
        Preconditions.checkArgument(blockData != null, "blockData");
        org.domi.furnace.api.world.BlockData d = ((org.bukkit.craftbukkit.block.data.CraftBlockData) blockData).furnace();
        EntityStates.write(furnaceHandle(), O, s -> s.setFallingBlock(d), "FallingBlock#setBlockData");
    }

    @Override
    public org.bukkit.block.BlockState getBlockState() {
        org.bukkit.block.BlockState state = getBlockData().createBlockState();
        org.domi.furnace.api.nbt.NbtCompound tile = EntityStates.read(furnaceHandle(), O, org.domi.furnace.api.entity.ObjectState::fallingTileData, null, "FallingBlock#getBlockState");
        if (tile != null && state instanceof org.bukkit.craftbukkit.block.CraftBlockEntityState be) be.furnaceLoadNbt(tile);
        return state;
    }

    @Override
    public void setBlockState(org.bukkit.block.BlockState blockState) {
        Preconditions.checkArgument(blockState != null, "blockState");
        setBlockData(blockState.getBlockData());
        if (blockState instanceof org.bukkit.craftbukkit.block.CraftBlockEntityState be) {
            org.domi.furnace.api.nbt.NbtCompound tile = be.furnaceSnapshotCopy();
            EntityStates.write(furnaceHandle(), O, s -> s.setFallingTileData(tile), "FallingBlock#setBlockState");
        }
    }

    @Override public boolean getDropItem() { return EntityStates.read(furnaceHandle(), O, org.domi.furnace.api.entity.ObjectState::fallingDropItem, true, "FallingBlock#getDropItem"); }

    @Override public void setDropItem(boolean drop) { EntityStates.write(furnaceHandle(), O, s -> s.setFallingDropItem(drop), "FallingBlock#setDropItem"); }

    @Override public boolean getCancelDrop() { return EntityStates.read(furnaceHandle(), O, org.domi.furnace.api.entity.ObjectState::fallingCancelDrop, false, "FallingBlock#getCancelDrop"); }

    @Override public void setCancelDrop(boolean cancelDrop) { EntityStates.write(furnaceHandle(), O, s -> s.setFallingCancelDrop(cancelDrop), "FallingBlock#setCancelDrop"); }

    @Override public boolean canHurtEntities() { return EntityStates.read(furnaceHandle(), O, org.domi.furnace.api.entity.ObjectState::fallingHurtEntities, false, "FallingBlock#canHurtEntities"); }

    @Override public void setHurtEntities(boolean hurtEntities) { EntityStates.write(furnaceHandle(), O, s -> s.setFallingHurtEntities(hurtEntities), "FallingBlock#setHurtEntities"); }

    @Override public float getDamagePerBlock() { return EntityStates.read(furnaceHandle(), O, org.domi.furnace.api.entity.ObjectState::fallingDamagePerBlock, 0.0F, "FallingBlock#getDamagePerBlock"); }

    @Override
    public void setDamagePerBlock(float damage) {
        Preconditions.checkArgument((double) damage >= 0.0, "damage must be >= 0.0, given %s", damage);
        EntityStates.write(furnaceHandle(), O, s -> s.setFallingDamagePerBlock(damage), "FallingBlock#setDamagePerBlock");
    }

    @Override public int getMaxDamage() { return EntityStates.read(furnaceHandle(), O, org.domi.furnace.api.entity.ObjectState::fallingMaxDamage, 40, "FallingBlock#getMaxDamage"); }

    @Override
    public void setMaxDamage(int damage) {
        Preconditions.checkArgument(damage >= 0, "damage must be >= 0, given %s", damage);
        EntityStates.write(furnaceHandle(), O, s -> s.setFallingMaxDamage(damage), "FallingBlock#setMaxDamage");
    }

    @Override public boolean doesAutoExpire() { return EntityStates.read(furnaceHandle(), O, org.domi.furnace.api.entity.ObjectState::fallingAutoExpire, true, "FallingBlock#doesAutoExpire"); }

    @Override public void shouldAutoExpire(boolean autoExpires) { EntityStates.write(furnaceHandle(), O, s -> s.setFallingAutoExpire(autoExpires), "FallingBlock#shouldAutoExpire"); }
}

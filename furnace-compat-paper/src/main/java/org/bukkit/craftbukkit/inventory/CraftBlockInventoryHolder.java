package org.bukkit.craftbukkit.inventory;

import com.google.common.base.Preconditions;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.LevelAccessor;
import org.bukkit.block.Block;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.BlockInventoryHolder;
import org.bukkit.inventory.Inventory;

/** Paper CraftBlockInventoryHolder: 블록 칸과 그 칸의 인벤토리를 쥔 주인(블록 창의 {@code getHolder}). */
public class CraftBlockInventoryHolder implements BlockInventoryHolder {

    private final Block block;
    private final Inventory inventory;

    public CraftBlockInventoryHolder(LevelAccessor world, BlockPos pos, Container inventory) {
        this.block = CraftBlock.at(world, pos);
        this.inventory = new CraftInventory(new org.domi.furnace.compat.paper.NmsContainerInventory(inventory), InventoryType.CHEST, inventory::getOwner);
    }

    public CraftBlockInventoryHolder(ContainerLevelAccess world, Inventory inventory) {
        Preconditions.checkArgument(world.isBlock());
        this.block = CraftBlock.at(world.getWorld(), world.getPosition());
        this.inventory = inventory;
    }

    @Override
    public Block getBlock() { return block; }

    @Override
    public Inventory getInventory() { return inventory; }
}

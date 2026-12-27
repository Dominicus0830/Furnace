package org.bukkit.craftbukkit.block;

/** 블록 엔티티 chiseled_bookshelf 의 블록 상태(Paper CraftChiseledBookshelf 이름). */
public class CraftChiseledBookshelf extends org.bukkit.craftbukkit.block.CraftBlockEntityState implements org.bukkit.block.ChiseledBookshelf {

    public CraftChiseledBookshelf(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftChiseledBookshelf(org.bukkit.World world, net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }

    @Override
    public int getLastInteractedSlot() { return snapshotNbt().getInt("last_interacted_slot"); }

    @Override
    public void setLastInteractedSlot(int slot) { snapshotNbt().putInt("last_interacted_slot", slot); }

    @Override
    public org.bukkit.inventory.ChiseledBookshelfInventory getInventory() { return (org.bukkit.inventory.ChiseledBookshelfInventory) super.getInventory(); }

    @Override
    public org.bukkit.inventory.ChiseledBookshelfInventory getSnapshotInventory() {
        return (org.bukkit.inventory.ChiseledBookshelfInventory) super.getSnapshotInventory();
    }

    @Override
    public int getSlot(org.bukkit.util.Vector p) {   // Paper CraftChiseledBookshelf.getSlot + ChiseledBookShelfBlock.getSection
        double u = switch (((org.bukkit.block.data.Directional) getBlockData()).getFacing().name()) {
            case "NORTH" -> 1.0 - p.getX();
            case "SOUTH" -> p.getX();
            case "WEST" -> p.getZ();
            case "EAST" -> 1.0 - p.getZ();
            default -> Double.NaN;
        };
        if (Double.isNaN(u)) return -1;
        float x = (float) u;
        int column = x < 0.375F ? 0 : x < 0.6875F ? 1 : 2;
        return column + ((float) p.getY() >= 0.5F ? 0 : 3);
    }
}

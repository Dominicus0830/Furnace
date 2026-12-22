package org.bukkit.block;

/** Paper 1.21.1 ChiseledBookshelf 의 형(종류 가르기용). */
public interface ChiseledBookshelf extends io.papermc.paper.block.TileStateInventoryHolder {

    /** 앞면에서 position(0..1 블록 안 좌표)이 가리키는 책 칸(0..5), 앞면이 수평이 아니면 -1. */
    int getSlot(org.bukkit.util.Vector position);

    /** 마지막으로 넣거나 뺀 칸(없으면 -1). */
    int getLastInteractedSlot();

    void setLastInteractedSlot(int lastInteractedSlot);

    @Override
    org.bukkit.inventory.ChiseledBookshelfInventory getInventory();

    @Override
    org.bukkit.inventory.ChiseledBookshelfInventory getSnapshotInventory();
}

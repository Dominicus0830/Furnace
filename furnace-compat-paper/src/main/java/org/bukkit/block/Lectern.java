package org.bukkit.block;

import org.bukkit.inventory.BlockInventoryHolder;
import org.bukkit.inventory.Inventory;
import org.jetbrains.annotations.NotNull;

/** Paper 1.21.1 Lectern 의 형(종류 가르기용). */
public interface Lectern extends io.papermc.paper.block.TileStateInventoryHolder {

    /** 펼친 쪽(0부터). */
    int getPage();

    void setPage(int page);

    /**
     * @return inventory
     * @see Container#getInventory()
     */
    @NotNull
    @Override
    Inventory getInventory();

    /**
     * @return snapshot inventory
     * @see Container#getSnapshotInventory()
     */
    @NotNull
    Inventory getSnapshotInventory();
}

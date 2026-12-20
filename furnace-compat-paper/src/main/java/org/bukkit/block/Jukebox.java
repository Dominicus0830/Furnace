package org.bukkit.block;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.JukeboxInventory;

/** Paper 1.21.1 Jukebox: 음반 한 장을 든 주크박스 블록 상태. */
public interface Jukebox extends io.papermc.paper.block.TileStateInventoryHolder {

    Material getPlaying();

    void setPlaying(Material record);

    boolean hasRecord();

    ItemStack getRecord();

    void setRecord(ItemStack record);

    boolean isPlaying();

    boolean startPlaying();

    void stopPlaying();

    boolean eject();

    @Override
    JukeboxInventory getInventory();

    @Override
    JukeboxInventory getSnapshotInventory();
}

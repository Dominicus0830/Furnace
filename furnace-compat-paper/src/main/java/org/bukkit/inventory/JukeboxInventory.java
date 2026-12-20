package org.bukkit.inventory;

/** 주크박스 칸(칸 1개: 음반). */
public interface JukeboxInventory extends Inventory {

    void setRecord(ItemStack record);

    ItemStack getRecord();

    @Override
    org.bukkit.block.Jukebox getHolder();
}

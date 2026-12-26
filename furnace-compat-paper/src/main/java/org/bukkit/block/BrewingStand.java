package org.bukkit.block;

import org.jetbrains.annotations.NotNull;

import org.bukkit.inventory.BrewerInventory;

/** Paper 1.21.1 BrewingStand: 양조대 블록 상태. */
public interface BrewingStand extends Container {

    int getBrewingTime();

    void setBrewingTime(int brewTime);





    int getFuelLevel();

    void setFuelLevel(int level);

    @Override
    BrewerInventory getInventory();

    @Override
    BrewerInventory getSnapshotInventory();
}

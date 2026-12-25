package org.bukkit.entity;

public interface Dolphin extends Ageable, WaterMob {


    void setHasFish(boolean hasFish);

    boolean hasFish();

    int getMoistness();

    void setMoistness(int moistness);

    @org.jetbrains.annotations.Nullable org.bukkit.Location getTreasureLocation();

    void setTreasureLocation(@org.jetbrains.annotations.Nullable org.bukkit.Location location);
}

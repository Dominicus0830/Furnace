package org.bukkit.entity;

public interface Phantom extends Flying, Enemy {


    int getSize();

    void setSize(int sz);

    @org.jetbrains.annotations.Nullable java.util.UUID getSpawningEntity();

    boolean shouldBurnInDay();

    void setShouldBurnInDay(boolean shouldBurnInDay);

    @org.jetbrains.annotations.NotNull org.bukkit.Location getAnchorLocation();

    void setAnchorLocation(@org.jetbrains.annotations.NotNull org.bukkit.Location location);
}

package org.bukkit.entity;

public interface Bat extends Ambient {


    boolean isAwake();

    void setAwake(boolean state);

    @org.jetbrains.annotations.Nullable org.bukkit.Location getTargetLocation();

    void setTargetLocation(@org.jetbrains.annotations.Nullable org.bukkit.Location location);
}

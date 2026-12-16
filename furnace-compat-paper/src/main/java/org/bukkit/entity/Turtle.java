package org.bukkit.entity;

public interface Turtle extends Animals {


    @org.jetbrains.annotations.NotNull org.bukkit.Location getHome();

    void setHome(@org.jetbrains.annotations.NotNull org.bukkit.Location location);

    boolean hasEgg();

    void setHasEgg(boolean hasEgg);

    boolean isLayingEgg();

    boolean isGoingHome();

    boolean isDigging();
}

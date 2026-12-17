package org.bukkit.entity;

public interface Shulker extends Golem, Enemy, org.bukkit.material.Colorable {


    @org.jetbrains.annotations.Nullable org.bukkit.DyeColor getColor();

    void setColor(@org.jetbrains.annotations.Nullable org.bukkit.DyeColor color);

    float getPeek();

    void setPeek(float value);

    @org.jetbrains.annotations.NotNull org.bukkit.block.BlockFace getAttachedFace();

    void setAttachedFace(@org.jetbrains.annotations.NotNull org.bukkit.block.BlockFace face);
}

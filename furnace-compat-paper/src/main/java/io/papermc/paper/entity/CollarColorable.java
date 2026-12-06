package io.papermc.paper.entity;

/** Paper 목걸이 색이 있는 엔티티(늑대·고양이). */
public interface CollarColorable {

    org.bukkit.DyeColor getCollarColor();

    void setCollarColor(org.bukkit.DyeColor color);
}

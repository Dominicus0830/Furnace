package org.bukkit.entity;

public interface Witch extends Raider, com.destroystokyo.paper.entity.RangedEntity {


    boolean isDrinkingPotion();

    int getPotionUseTimeLeft();

    void setPotionUseTimeLeft(int ticks);

    @org.jetbrains.annotations.NotNull org.bukkit.inventory.ItemStack getDrinkingPotion();

    void setDrinkingPotion(@org.jetbrains.annotations.Nullable org.bukkit.inventory.ItemStack potion);
}

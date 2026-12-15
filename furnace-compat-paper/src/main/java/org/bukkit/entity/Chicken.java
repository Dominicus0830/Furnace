package org.bukkit.entity;

public interface Chicken extends Animals {

    int getEggLayTime();

    void setEggLayTime(int eggLayTime);

    boolean isChickenJockey();

    void setIsChickenJockey(boolean isChickenJockey);
}

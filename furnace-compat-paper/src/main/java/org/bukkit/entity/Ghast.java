package org.bukkit.entity;

public interface Ghast extends Flying, Enemy {

    boolean isCharging();

    void setCharging(boolean charging);

    int getExplosionPower();

    void setExplosionPower(int explosionPower);
}

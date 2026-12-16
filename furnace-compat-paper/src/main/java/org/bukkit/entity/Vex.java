package org.bukkit.entity;

public interface Vex extends Monster {


    @org.jetbrains.annotations.Nullable Mob getSummoner();

    void setSummoner(@org.jetbrains.annotations.Nullable Mob summoner);

    boolean hasLimitedLifetime();

    void setLimitedLifetime(boolean hasLimitedLifetime);

    int getLimitedLifetimeTicks();

    void setLimitedLifetimeTicks(int ticks);

    boolean isCharging();

    void setCharging(boolean charging);

    @org.jetbrains.annotations.Nullable org.bukkit.Location getBound();

    void setBound(@org.jetbrains.annotations.Nullable org.bukkit.Location location);

    int getLifeTicks();

    void setLifeTicks(int lifeTicks);

    boolean hasLimitedLife();
}

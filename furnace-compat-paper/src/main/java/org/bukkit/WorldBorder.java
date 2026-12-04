package org.bukkit;

import java.util.concurrent.TimeUnit;

/** Bukkit WorldBorder(Paper 1.21.1 API 와 같은 메서드). 서버 경계를 Bukkit 이 보는 모양 — 구현은 {@code CraftWorldBorder}. */
public interface WorldBorder {

    World getWorld();

    void reset();

    double getSize();

    void setSize(double newSize);

    void setSize(double newSize, long seconds);

    void setSize(double newSize, TimeUnit unit, long time);

    Location getCenter();

    void setCenter(double x, double z);

    void setCenter(Location location);

    double getDamageBuffer();

    void setDamageBuffer(double blocks);

    double getDamageAmount();

    void setDamageAmount(double damage);

    int getWarningTime();

    void setWarningTime(int time);

    int getWarningDistance();

    void setWarningDistance(int distance);

    boolean isInside(Location location);

    double getMaxSize();

    double getMaxCenterCoordinate();
}

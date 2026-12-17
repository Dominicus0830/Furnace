package org.bukkit.entity;

/** 안장을 얹고 조종하는 동물(돼지·스트라이더). */
public interface Steerable extends Animals {

    boolean hasSaddle();

    void setSaddle(boolean saddled);

    int getBoostTicks();

    void setBoostTicks(int ticks);

    int getCurrentBoostTicks();

    void setCurrentBoostTicks(int ticks);

    org.bukkit.Material getSteerMaterial();
}

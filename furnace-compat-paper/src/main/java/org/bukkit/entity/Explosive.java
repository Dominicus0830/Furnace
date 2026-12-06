package org.bukkit.entity;

/** 터지는 엔티티(점화된 TNT·불덩이 계열, Paper Explosive): 폭발 세기·불. */
public interface Explosive extends Entity {

    void setYield(float yield);

    float getYield();

    void setIsIncendiary(boolean isIncendiary);

    boolean isIncendiary();
}

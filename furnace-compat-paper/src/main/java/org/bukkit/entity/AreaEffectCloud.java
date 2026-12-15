package org.bukkit.entity;

/** Paper 1.21.1 AreaEffectCloud: 반경·지속·대기·재적용 간격(효과·입자·색은 아직 없다). */
public interface AreaEffectCloud extends Entity {

    float getRadius();

    void setRadius(float value);

    float getRadiusOnUse();

    void setRadiusOnUse(float value);

    float getRadiusPerTick();

    void setRadiusPerTick(float value);

    int getDuration();

    void setDuration(int value);

    int getDurationOnUse();

    void setDurationOnUse(int value);

    int getWaitTime();

    void setWaitTime(int value);

    int getReapplicationDelay();

    void setReapplicationDelay(int value);
}

package org.bukkit.entity;

public interface Guardian extends Monster {


    boolean setLaser(boolean activated);

    boolean hasLaser();

    int getLaserDuration();

    void setLaserTicks(int ticks);

    int getLaserTicks();

    @Deprecated
    boolean isElder();

    @Deprecated
    void setElder(boolean shouldBeElder);

    boolean isMoving();
}

package org.bukkit.entity;

public interface Ravager extends Raider {


    int getAttackTicks();

    void setAttackTicks(int ticks);

    int getStunnedTicks();

    void setStunnedTicks(int ticks);

    int getRoarTicks();

    void setRoarTicks(int ticks);
}

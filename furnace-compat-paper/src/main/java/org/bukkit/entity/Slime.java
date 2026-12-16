package org.bukkit.entity;

public interface Slime extends Mob, Enemy {


    int getSize();

    void setSize(int size);

    boolean canWander();

    void setWander(boolean canWander);
}

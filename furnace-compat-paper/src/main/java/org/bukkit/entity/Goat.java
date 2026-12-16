package org.bukkit.entity;

public interface Goat extends Animals {


    boolean hasLeftHorn();

    void setLeftHorn(boolean hasHorn);

    boolean hasRightHorn();

    void setRightHorn(boolean hasHorn);

    boolean isScreaming();

    void setScreaming(boolean screaming);
}

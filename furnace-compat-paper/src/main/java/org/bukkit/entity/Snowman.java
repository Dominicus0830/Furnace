package org.bukkit.entity;

public interface Snowman extends Golem, io.papermc.paper.entity.Shearable, com.destroystokyo.paper.entity.RangedEntity {

    boolean isDerp();

    void setDerp(boolean derpMode);
}

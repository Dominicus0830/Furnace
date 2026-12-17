package org.bukkit.entity.minecart;

/** Paper 1.21.1 ExplosiveMinecart: TNT 수레. */
public interface ExplosiveMinecart extends org.bukkit.entity.Minecart {

    void setFuseTicks(int ticks);

    int getFuseTicks();

    void ignite();

    boolean isIgnited();

    void explode();

    void explode(double power);
}

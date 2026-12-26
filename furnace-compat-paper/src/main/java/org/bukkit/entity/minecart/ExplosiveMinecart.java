package org.bukkit.entity.minecart;

/** Paper ExplosiveMinecart: TNT 수레. 1.21.3 부터 폭발 세기·불도 정한다. */
public interface ExplosiveMinecart extends org.bukkit.entity.Minecart, org.bukkit.entity.Explosive {

    void setFuseTicks(int ticks);

    int getFuseTicks();

    void ignite();

    boolean isIgnited();

    void explode();

    void explode(double power);

    float getExplosionSpeedFactor();

    void setExplosionSpeedFactor(float factor);
}

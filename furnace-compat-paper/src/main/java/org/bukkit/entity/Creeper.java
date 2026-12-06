package org.bukkit.entity;

/** 크리퍼(Paper 1.21.1). */
public interface Creeper extends Monster {

    boolean isPowered();

    /** 충전을 바꾼다(CreeperPowerEvent SET_ON·SET_OFF 를 내고 취소면 그대로). */
    void setPowered(boolean value);

    void setMaxFuseTicks(int ticks);

    int getMaxFuseTicks();

    void setFuseTicks(int ticks);

    int getFuseTicks();

    void setExplosionRadius(int radius);

    int getExplosionRadius();

    /** 바로 터뜨린다(ExplosionPrimeEvent). */
    void explode();

    /** 그 엔티티가 점화한 것으로 남기고 점화한다. */
    void ignite(Entity entity);

    void ignite();

    Entity getIgniter();

    void setIgnited(boolean ignited);

    boolean isIgnited();
}

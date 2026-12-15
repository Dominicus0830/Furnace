package org.bukkit.entity;

public interface Endermite extends Monster {

    int getLifetimeTicks();

    void setLifetimeTicks(int ticks);

    /** @deprecated 지금은 항상 false. */
    @Deprecated
    boolean isPlayerSpawned();

    /** @deprecated 아무 일도 하지 않는다(Paper 와 같다). */
    @Deprecated
    void setPlayerSpawned(boolean playerSpawned);
}

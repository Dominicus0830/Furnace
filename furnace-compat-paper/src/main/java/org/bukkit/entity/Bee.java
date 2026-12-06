package org.bukkit.entity;

/** Paper 1.21.1 Bee — 벌집·꽃·꿀가루·쏨·화남·벌집 대기·구르기 고정·수분 뒤 작물/틱. */
public interface Bee extends Animals {

    org.bukkit.Location getHive();

    void setHive(org.bukkit.Location location);

    org.bukkit.Location getFlower();

    void setFlower(org.bukkit.Location location);

    boolean hasNectar();

    void setHasNectar(boolean nectar);

    boolean hasStung();

    void setHasStung(boolean stung);

    int getAnger();

    void setAnger(int anger);

    int getCannotEnterHiveTicks();

    void setCannotEnterHiveTicks(int ticks);

    void setRollingOverride(net.kyori.adventure.util.TriState rolling);

    net.kyori.adventure.util.TriState getRollingOverride();

    boolean isRolling();

    void setCropsGrownSincePollination(int crops);

    int getCropsGrownSincePollination();

    void setTicksSincePollination(int ticks);

    int getTicksSincePollination();
}

package org.bukkit.entity;

public interface Zoglin extends Monster, Ageable {

    /** @deprecated Ageable 의 isAdult 를 쓴다. */
    @Deprecated
    boolean isBaby();

    /** @deprecated Ageable 의 setBaby()/setAdult() 를 쓴다. */
    @Deprecated
    void setBaby(boolean flag);
}

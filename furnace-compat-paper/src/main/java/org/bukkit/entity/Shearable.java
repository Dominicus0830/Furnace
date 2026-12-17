package org.bukkit.entity;

/** Paper 1.21.1 Shearable: 깎인 상태(양·늪지 해골). */
public interface Shearable {

    boolean isSheared();

    void setSheared(boolean flag);
}

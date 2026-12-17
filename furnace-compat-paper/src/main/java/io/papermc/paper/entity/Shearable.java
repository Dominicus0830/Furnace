package io.papermc.paper.entity;

/** Paper 1.21.1 Shearable: 깎을 수 있는 엔티티(양·늪지 해골·무쇼·눈사람). */
public interface Shearable extends org.bukkit.entity.Entity {

    /** 플레이어 소리 출처로 깎는다. */
    default void shear() { shear(net.kyori.adventure.sound.Sound.Source.PLAYER); }

    void shear(net.kyori.adventure.sound.Sound.Source source);

    boolean readyToBeSheared();
}

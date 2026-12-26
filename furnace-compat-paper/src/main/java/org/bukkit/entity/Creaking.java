// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.entity;

/** Paper 1.21.1 Creaking 의 형(종류 가르기용). 메서드는 아직 없다. */
public interface Creaking extends Monster {

    void activate(Player player);

    void deactivate();

    org.bukkit.Location getHome();

    boolean isActive();
}

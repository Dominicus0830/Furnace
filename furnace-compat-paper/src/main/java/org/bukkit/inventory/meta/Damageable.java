package org.bukkit.inventory.meta;

public interface Damageable extends ItemMeta {

    boolean hasDamage();

    int getDamage();

    void setDamage(int damage);

    /** damage 칸이 정해졌는가(0 으로 정했어도 참). */
    boolean hasDamageValue();

    /** damage 칸을 비워 종류 기본값으로 되돌린다. */
    void resetDamage();

    boolean hasMaxDamage();

    /** 칸이 없으면 IllegalStateException — hasMaxDamage 로 먼저 본다. */
    int getMaxDamage();

    /** null 이면 칸을 비운다. 0 이하는 IllegalArgumentException. */
    void setMaxDamage(Integer maxDamage);

    Damageable clone();
}

package org.bukkit.inventory.meta;

import org.jetbrains.annotations.NotNull;

public interface Damageable extends ItemMeta {

    boolean hasDamage();

    int getDamage();

    void setDamage(int damage);











    Damageable clone();
}

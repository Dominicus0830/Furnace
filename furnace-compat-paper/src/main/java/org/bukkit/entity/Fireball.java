package org.bukkit.entity;

import org.bukkit.util.Vector;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.bukkit.inventory.ItemStack;

public interface Fireball extends Projectile, Explosive {






    @Deprecated
    @NotNull org.bukkit.util.Vector getDirection();

    @Deprecated
    void setDirection(@NotNull org.bukkit.util.Vector direction);




}

package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.bukkit.inventory.ItemStack;

public interface Fireball extends Projectile, Explosive {


    @NotNull org.bukkit.util.Vector getAcceleration();

    void setAcceleration(@NotNull org.bukkit.util.Vector acceleration);

    @Deprecated
    @NotNull org.bukkit.util.Vector getDirection();

    @Deprecated
    void setDirection(@NotNull org.bukkit.util.Vector direction);

    @Deprecated
    @NotNull org.bukkit.util.Vector getPower();

    @Deprecated
    void setPower(@NotNull org.bukkit.util.Vector power);
}

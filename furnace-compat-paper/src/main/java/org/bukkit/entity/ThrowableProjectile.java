package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface ThrowableProjectile extends Projectile {


    @NotNull org.bukkit.inventory.ItemStack getItem();

    void setItem(@NotNull org.bukkit.inventory.ItemStack item);
}

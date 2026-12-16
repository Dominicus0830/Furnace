package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.bukkit.inventory.ItemStack;

public interface SizedFireball extends Fireball {


    @NotNull ItemStack getDisplayItem();

    void setDisplayItem(@NotNull ItemStack item);
}

package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface ThrownPotion extends ThrowableProjectile {


    @NotNull java.util.Collection<org.bukkit.potion.PotionEffect> getEffects();

    @NotNull org.bukkit.inventory.ItemStack getItem();

    void setItem(@NotNull org.bukkit.inventory.ItemStack item);

    void splash();

    @NotNull org.bukkit.inventory.meta.PotionMeta getPotionMeta();

    void setPotionMeta(@NotNull org.bukkit.inventory.meta.PotionMeta meta);
}

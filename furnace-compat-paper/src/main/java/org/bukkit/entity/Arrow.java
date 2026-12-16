package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Arrow extends AbstractArrow {


    boolean addCustomEffect(@NotNull org.bukkit.potion.PotionEffect effect, boolean override);

    void clearCustomEffects();

    @Deprecated
    @NotNull org.bukkit.potion.PotionData getBasePotionData();

    @Nullable org.bukkit.potion.PotionType getBasePotionType();

    @Nullable org.bukkit.Color getColor();

    @NotNull java.util.List<org.bukkit.potion.PotionEffect> getCustomEffects();

    boolean hasCustomEffect(@Nullable org.bukkit.potion.PotionEffectType type);

    boolean hasCustomEffects();

    boolean removeCustomEffect(@NotNull org.bukkit.potion.PotionEffectType type);

    @Deprecated
    void setBasePotionData(@NotNull org.bukkit.potion.PotionData data);

    void setBasePotionType(@Nullable org.bukkit.potion.PotionType type);

    void setColor(@Nullable org.bukkit.Color color);
}

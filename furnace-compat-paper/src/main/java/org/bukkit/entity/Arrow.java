package org.bukkit.entity;

import java.util.List;
import org.bukkit.Color;
import org.bukkit.potion.PotionData;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Arrow extends AbstractArrow {


    boolean addCustomEffect(@NotNull org.bukkit.potion.PotionEffect effect, boolean override);

    void clearCustomEffects();

    @Deprecated
    @NotNull org.bukkit.potion.PotionData getBasePotionData();



    @Nullable org.bukkit.Color getColor();

    @NotNull java.util.List<org.bukkit.potion.PotionEffect> getCustomEffects();

    boolean hasCustomEffect(@Nullable org.bukkit.potion.PotionEffectType type);

    boolean hasCustomEffects();

    boolean removeCustomEffect(@NotNull org.bukkit.potion.PotionEffectType type);

    @Deprecated
    void setBasePotionData(@NotNull org.bukkit.potion.PotionData data);



    void setColor(@Nullable org.bukkit.Color color);
}

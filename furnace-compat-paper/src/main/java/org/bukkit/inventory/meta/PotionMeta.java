package org.bukkit.inventory.meta;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import org.bukkit.Color;
import org.bukkit.potion.PotionData;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;

/** 물약·투척 물약·잔류 물약·감정 화살의 메타(Paper 1.21.1 PotionMeta). 값은 minecraft:potion_contents 컴포넌트에서 읽고 쓴다. */
public interface PotionMeta extends ItemMeta {

    @Deprecated
    void setBasePotionData(PotionData data);

    @Deprecated
    PotionData getBasePotionData();







    boolean hasCustomEffects();

    List<PotionEffect> getCustomEffects();

    boolean addCustomEffect(PotionEffect effect, boolean overwrite);

    boolean removeCustomEffect(PotionEffectType type);

    boolean hasCustomEffect(PotionEffectType type);

    boolean setMainEffect(PotionEffectType type);

    boolean clearCustomEffects();

    boolean hasColor();

    Color getColor();

    void setColor(Color color);

    boolean hasCustomName();

    String getCustomName();

    void setCustomName(String customName);

    PotionMeta clone();
}

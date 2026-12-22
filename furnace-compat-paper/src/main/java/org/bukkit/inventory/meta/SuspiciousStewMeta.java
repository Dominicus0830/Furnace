package org.bukkit.inventory.meta;

import io.papermc.paper.potion.SuspiciousEffectEntry;
import java.util.List;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** 수상한 스튜의 효과. */
public interface SuspiciousStewMeta extends ItemMeta {

    boolean hasCustomEffects();

    List<PotionEffect> getCustomEffects();

    @Deprecated
    boolean addCustomEffect(PotionEffect effect, boolean overwrite);

    boolean addCustomEffect(SuspiciousEffectEntry suspiciousEffectEntry, boolean overwrite);

    boolean removeCustomEffect(PotionEffectType type);

    boolean hasCustomEffect(PotionEffectType type);

    boolean clearCustomEffects();

    @Override
    SuspiciousStewMeta clone();
}

package org.bukkit.inventory.meta;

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

    void setBasePotionType(PotionType type);

    PotionType getBasePotionType();

    boolean hasBasePotionType();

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

    /** Paper 1.21.2+: potion_contents 의 custom_name(아이템 이름을 만드는 물약 이름). */
    default boolean hasCustomPotionName() { return hasCustomName(); }

    default String getCustomPotionName() { return getCustomName(); }

    default void setCustomPotionName(String customName) { setCustomName(customName); }

    PotionMeta clone();
}

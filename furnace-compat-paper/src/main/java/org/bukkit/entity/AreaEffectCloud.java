package org.bukkit.entity;

import java.util.List;
import org.bukkit.Color;
import org.bukkit.potion.PotionData;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.projectiles.ProjectileSource;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import org.bukkit.Particle;

/** Paper 1.21.1 AreaEffectCloud: 반경·지속·대기·재적용 간격·사용자 지정 효과·기본 물약·색·입자·source·소유자. */
public interface AreaEffectCloud extends Entity {

    float getRadius();

    void setRadius(float value);

    float getRadiusOnUse();

    void setRadiusOnUse(float value);

    float getRadiusPerTick();

    void setRadiusPerTick(float value);

    int getDuration();

    void setDuration(int value);

    int getDurationOnUse();

    void setDurationOnUse(int value);

    int getWaitTime();

    void setWaitTime(int value);

    int getReapplicationDelay();

    void setReapplicationDelay(int value);

    /** @deprecated 기본 물약을 PotionData 로(없으면 WATER). */
    @Deprecated
    org.bukkit.potion.PotionData getBasePotionData();

    /** @deprecated PotionData 로 기본 물약을 바꾼다(extended·upgraded 는 LONG_·STRONG_ 종류가 된다). */
    @Deprecated
    void setBasePotionData(org.bukkit.potion.PotionData data);





    /** 구름 색(기본 물약·효과 색 평균 또는 사용자 지정). */
    org.bukkit.Color getColor();

    /** 사용자 지정 색(null 이면 지운다). */
    void setColor(org.bukkit.Color color);

    boolean hasCustomEffects();

    java.util.List<org.bukkit.potion.PotionEffect> getCustomEffects();

    /** 같은 종류가 이미 있으면 override 일 때만 바꾸고 true, 아니면 false. */
    boolean addCustomEffect(org.bukkit.potion.PotionEffect effect, boolean override);

    boolean removeCustomEffect(org.bukkit.potion.PotionEffectType type);

    boolean hasCustomEffect(org.bukkit.potion.PotionEffectType type);

    void clearCustomEffects();

    Particle getParticle();

    default void setParticle(Particle particle) { setParticle(particle, null); }

    /** 입자와 그 옵션(Particle#getDataType 형, 옵션이 없는 종류는 null). */
    <T> void setParticle(Particle particle, T data);

    /** 효과를 만든 쪽(살아 있는 엔티티). 없거나 찾을 수 없으면 null. */
    org.bukkit.projectiles.ProjectileSource getSource();

    /** 살아 있는 엔티티면 그 쪽을, 아니면 비운다. */
    void setSource(org.bukkit.projectiles.ProjectileSource source);

    java.util.UUID getOwnerUniqueId();

    void setOwnerUniqueId(java.util.UUID uuid);
}

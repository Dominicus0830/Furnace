package org.bukkit.block;

/** Paper 1.21.1 Beacon: 신호기 블록 상태. 값은 스냅숏(사본)의 것이고 {@link #update} 해야 블록에 실린다. */
public interface Beacon extends io.papermc.paper.block.LockableTileState {

    /** 지금 이 신호기가 효과를 주는 범위 안의 플레이어(월드의 신호기 기준, 관전자 포함 여부는 범위 128 을 넘는지로 갈린다). */
    java.util.Collection<org.bukkit.entity.LivingEntity> getEntitiesInRange();

    /** 피라미드 단 수(0~4). */
    int getTier();

    org.bukkit.potion.PotionEffect getPrimaryEffect();

    void setPrimaryEffect(org.bukkit.potion.PotionEffectType effect);

    org.bukkit.potion.PotionEffect getSecondaryEffect();

    void setSecondaryEffect(org.bukkit.potion.PotionEffectType effect);

    double getEffectRange();

    void setEffectRange(double range);

    void resetEffectRange();
}

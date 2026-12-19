// 엔티티가 피해를 받기 직전에 맞는 엔티티를 가진 region 스레드에서 불린다. 취소하면 피해를 받지 않는다.
// damage 는 방어력과 인챈트를 적용하기 전의 원본 피해다(최종 피해는 다음 단계에서 나온다). setDamage 로 바꾼 값이 이후 계산에 쓰인다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class EntityDamageEvent extends EntityEvent implements Cancellable, org.domi.furnace.api.event.cause.Caused {

    private final String cause;
    private float damage;
    private boolean cancelled;
    private org.domi.furnace.api.event.cause.CauseChain causeChain = org.domi.furnace.api.event.cause.CauseChain.NONE;
    private Entity directEntity;
    private Entity causingEntity;
    private DamagePreview preview;
    private double[] modifierOverride;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    public EntityDamageEvent(Entity entity, String cause, float damage) {
        super(entity);
        this.cause = cause;
        this.damage = damage;
    }

    public EntityDamageEvent(Entity entity, String cause, float damage, org.domi.furnace.api.event.cause.CauseChain causeChain) {
        this(entity, cause, damage);
        if (causeChain != null) this.causeChain = causeChain;
    }

    /**
     * @param directEntity  직접 맞힌 엔티티(화살, TNT, 때린 몹, 플레이어. 바닐라 DamageSource.getDirectEntity), 없으면 null
     * @param causingEntity 그 피해의 주인(화살을 쏜 쪽, TNT 를 켠 쪽. 바닐라 DamageSource.getEntity), 없으면 null
     */
    public EntityDamageEvent(Entity entity, String cause, float damage, org.domi.furnace.api.event.cause.CauseChain causeChain,
                             Entity directEntity, Entity causingEntity) {
        this(entity, cause, damage, causeChain);
        this.directEntity = directEntity;
        this.causingEntity = causingEntity;
    }

    /** 서버 전용: 생물 피해면 이벤트 시점 바닐라 단계 식을 붙인다(호환 계층이 Bukkit DamageModifier 를 만든다). */
    public EntityDamageEvent withPreview(DamagePreview preview) {
        this.preview = preview;
        return this;
    }

    /** 이벤트 시점 바닐라 단계 식(호환 계층용). 생물이 아닌 엔티티·서버가 붙이지 않은 이벤트면 null. */
    public DamagePreview preview() { return preview; }

    /**
     * 호환 계층용: 플러그인이 단계 값(Bukkit DamageModifier)을 직접 바꿨을 때 단계마다 더하는 값 8칸({@link DamagePreview#BASE} ~
     * {@link DamagePreview#ABSORPTION}, 적용 안 되는 단계는 0). 있으면 서버는 바닐라 단계 계산 대신 이 값들로 Paper 규칙대로 피해를 끝낸다
     * (최종 피해 = 합). BASE 칸은 {@link #damage()} 와 같아야 한다. null 이면 지운다.
     */
    public void setModifierOverride(double[] values) {
        if (values != null && values.length != DamagePreview.COUNT) throw new IllegalArgumentException("need " + DamagePreview.COUNT + " modifier values: " + values.length);
        this.modifierOverride = values == null ? null : values.clone();
    }

    /** 호환 계층이 정한 단계 값(복사본), 없으면 null. */
    public double[] modifierOverride() { return modifierOverride == null ? null : modifierOverride.clone(); }

    /** 직접 맞힌 엔티티의 이벤트 시점 스냅샷(화살, TNT, 때린 몹, 플레이어). 환경 피해·블록 피해면 null. */
    public Entity directEntity() { return directEntity; }

    /** 피해의 주인(쏜 쪽·켠 쪽)의 이벤트 시점 스냅샷. 근접 공격이면 directEntity 와 같은 엔티티, 모르면 null. */
    public Entity causingEntity() { return causingEntity; }

    /**
     * 누가 또는 무엇이 피해를 줬는지를 나타낸다. 맨 앞이 직접 맞힌 것(action damage, 화살·TNT·때린 몹)이고, 그 뒤가 그것의 원인(쏜 쪽, 켠 플레이어)이다.
     * 환경 피해(낙하, 용암, 굶주림 등)는 NONE 이다. 종류는 {@link #cause()} 로 알 수 있다.
     */
    @Override
    public org.domi.furnace.api.event.cause.CauseChain causeChain() { return causeChain; }

    /** 피해 종류 키(minecraft:fall, minecraft:player_attack 등). */
    public String cause() { return cause; }

    public float damage() { return damage; }

    public void setDamage(float damage) {
        if (!(damage >= 0f)) throw new IllegalArgumentException("damage must be at least 0: " + damage);
        this.damage = damage;
    }
}

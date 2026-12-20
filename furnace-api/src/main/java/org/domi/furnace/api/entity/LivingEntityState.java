// 살아 있는 엔티티의 지금 상태 손잡이. EntityState 에 상태 효과와 밀림(충돌) 여부를 더한 것이며 같은 소유 스레드 규칙을 따른다.
package org.domi.furnace.api.entity;

import java.util.List;
import java.util.Optional;
import org.domi.furnace.api.entity.attribute.Attribute;
import org.domi.furnace.api.entity.attribute.AttributeInstance;

public interface LivingEntityState extends EntityState, LivingValues {

    /** 지금 체력. LivingEntity.health() 는 핸들을 만든 시점 값이고, 이것은 소유 스레드에서 읽는 지금 값이다. */
    float health();

    /** 지금 최대 체력(속성 반영). */
    float maxHealth();

    /** 지금 길들었나(길들이는 동물·말 무리). 길들일 수 없는 엔티티는 false. */
    default boolean tamed() { return false; }

    /** 0..최대 체력으로 잘라 곧바로 적용한다. 0 이하면 죽는다(LivingEntity.updateHealth 와 같다). 사라진 엔티티에는 아무 일도 하지 않는다. */
    void setHealth(float health);

    /** 걸린 효과(걸린 순서). */
    List<MobEffect> effects();

    /** 그 종류의 효과(없으면 empty). */
    Optional<MobEffect> effect(String type);

    /**
     * 바닐라 LivingEntity.addEffect. 없으면 걸고, 같은 종류가 있으면 더 세거나 더 긴 쪽으로 갱신한다(약한 것은 숨은 효과로 남는다).
     *
     * <p>걸 수 없는 엔티티나 종류(언데드의 재생·독 등)이거나 바뀐 것이 없으면 false 다.
     * <p>투명 효과는 투명 비트를, 속성 효과는 속성을 곧바로 맞춘다.
     * <p>모르는 종류는 IllegalArgumentException 을 던진다.
     * <p>EntityPotionEffectEvent 를 원인 PLUGIN 으로 낸다(Paper addPotionEffect 와 같다). 취소되면 false.
     */
    boolean addEffect(MobEffect effect);

    /** {@link #addEffect(MobEffect)} 를 그 원인으로 한다(호환 계층이 NMS 호출의 원인을 그대로 넘길 때). */
    default boolean addEffect(MobEffect effect, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause cause) { return addEffect(effect); }

    /** 그 종류의 효과를 지운다. 있었으면(취소되지 않았으면) true. 모르는 종류는 IllegalArgumentException. 원인 PLUGIN. */
    boolean removeEffect(String type);

    /** {@link #removeEffect(String)} 를 그 원인으로 한다. */
    default boolean removeEffect(String type, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause cause) { return removeEffect(type); }

    /** 모든 효과를 지운다(효과마다 EntityPotionEffectEvent CLEARED, 원인 PLUGIN — 취소된 효과는 남는다). 지운 수를 돌려준다. */
    int clearEffects();

    /** {@link #clearEffects()} 를 그 원인으로 한다. */
    default int clearEffects(org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause cause) { return clearEffects(); }

    /**
     * 다른 엔티티에 밀리고 미는가(Paper LivingEntity#isCollidable). 기본 true 이며 저장되지 않는다.
     * false 면 바닐라 isPushable 이 false 가 되어 다른 엔티티가 이 엔티티를 밀지 않고, 이 엔티티도 다른 엔티티를 밀지 않는다.
     * 클라이언트의 예측(플레이어 자신이 밀리는 것)은 그대로다.
     */
    boolean isCollidable();

    void setCollidable(boolean collidable);

    // ------------------------------------------------------------------ 속성 (지금 값, 곧바로 쓴다)

    /** 이 속성의 지금 값 손잡이. 엔티티가 그 속성을 가지지 않으면 empty. */
    Optional<AttributeInstance> attribute(Attribute attribute);

    /** 이 엔티티가 가진 속성들(레지스트리 순서). */
    List<Attribute> attributes();

    /** 없는 속성을 단다(Paper registerAttribute). 기본값은 속성 기본값이고 클라이언트로는 보내지 않는다. 이미 있으면 false. */
    boolean registerAttribute(Attribute attribute);

    /** 멀어지면 사라질 수 있는가: 몹이고 PersistenceRequired 가 아닐 때만 true(Paper getRemoveWhenFarAway). */
    default boolean removeWhenFarAway() { return false; }

    /** 몹의 PersistenceRequired 를 !remove 로(Paper setRemoveWhenFarAway). 몹이 아니면 아무 일도 없다. */
    default void setRemoveWhenFarAway(boolean remove) {}

    /** 바닐라 generic 피해를 받을 때 나는 소리 이름("minecraft:entity.pig.hurt"), 없으면 null(Paper LivingEntity#getHurtSound). */
    default String hurtSound() { throw new UnsupportedOperationException("hurtSound"); }

    /** 죽을 때 소리 이름, 없으면 null(Paper LivingEntity#getDeathSound). */
    default String deathSound() { throw new UnsupportedOperationException("deathSound"); }

    /** 낙하 소리 이름: big=false 작은 것(떨어진 높이 4 이하), true 큰 것(Paper getFallDamageSoundSmall·Big). */
    default String fallSound(boolean big) { throw new UnsupportedOperationException("fallSound"); }

    /** 이 엔티티가 그 칸을 쓸 수 있는가(바닐라 LivingEntity.canUseSlot — 생물 기본 false, 몹·갑옷 거치대는 body 만 빼고, 늑대·말·라마는 모두). 칸 이름은 {@link #equipment(String)} 와 같다. */
    default boolean canUseSlot(String slot) { throw new UnsupportedOperationException("canUseSlot"); }

    /** 장비 칸의 아이템(칸 이름은 바닐라 mainhand·offhand·feet·legs·chest·head·body, 바닐라 getItemBySlot). */
    default org.domi.furnace.api.item.ItemStack equipment(String slot) { throw new UnsupportedOperationException("equipment"); }

    /**
     * 장비 칸을 바꾼다(바닐라 setItemSlot). silent 면 장착 소리·게임 이벤트 없이(Paper setItemSlot(slot, item, silent)).
     * 모르는 칸 이름이면 IllegalArgumentException.
     */
    default void setEquipment(String slot, org.domi.furnace.api.item.ItemStack stack, boolean silent) { throw new UnsupportedOperationException("setEquipment"); }

    /** 죽을 때 그 칸을 떨어뜨릴 확률(몹이 아니면 1 — Paper CraftEntityEquipment). */
    default float equipmentDropChance(String slot) { return 1.0F; }

    /** 떨어뜨릴 확률을 정한다. 몹이 아니면 IllegalArgumentException("Cannot set drop chance for non-Mob entity"). */
    default void setEquipmentDropChance(String slot, float chance) { throw new IllegalArgumentException("Cannot set drop chance for non-Mob entity"); }
}

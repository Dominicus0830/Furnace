package org.bukkit.event.entity;

import com.google.common.base.Function;
import java.util.Map;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

/**
 * 엔티티가 다른 엔티티에게 피해를 받기 직전(Paper 1.21.1 과 같다). 처리기 목록은 EntityDamageEvent 의 것을 나눠 쓴다(그래서 EntityDamageEvent
 * 처리기도 이 이벤트를 받는다). damager 는 직접 맞힌 엔티티(화살·TNT·때린 몹·플레이어)다.
 */
public class EntityDamageByEntityEvent extends EntityDamageEvent {

    private final Entity damager;
    private final boolean critical;

    @Deprecated(forRemoval = true)
    public EntityDamageByEntityEvent(@NotNull Entity damager, @NotNull Entity damagee, @NotNull DamageCause cause, double damage) {
        this(damager, damagee, cause, DamageSource.builder(DamageType.GENERIC).withCausingEntity(damager).withDirectEntity(damager).build(), damage);
    }

    @Deprecated
    public EntityDamageByEntityEvent(@NotNull Entity damager, @NotNull Entity damagee, @NotNull DamageCause cause, @NotNull DamageSource damageSource, double damage) {
        super(damagee, cause, damageSource, damage);
        this.damager = damager;
        this.critical = false;
    }

    @Deprecated(forRemoval = true)
    public EntityDamageByEntityEvent(@NotNull Entity damager, @NotNull Entity damagee, @NotNull DamageCause cause, @NotNull Map<DamageModifier, Double> modifiers,
                                     @NotNull Map<DamageModifier, ? extends Function<? super Double, Double>> modifierFunctions) {
        this(damager, damagee, cause, DamageSource.builder(DamageType.GENERIC).withCausingEntity(damager).withDirectEntity(damager).build(), modifiers, modifierFunctions);
    }

    @Deprecated
    public EntityDamageByEntityEvent(@NotNull Entity damager, @NotNull Entity damagee, @NotNull DamageCause cause, @NotNull DamageSource damageSource,
                                     @NotNull Map<DamageModifier, Double> modifiers, @NotNull Map<DamageModifier, ? extends Function<? super Double, Double>> modifierFunctions) {
        super(damagee, cause, damageSource, modifiers, modifierFunctions);
        this.damager = damager;
        this.critical = false;
    }

    @ApiStatus.Internal
    public EntityDamageByEntityEvent(@NotNull Entity damager, @NotNull Entity damagee, @NotNull DamageCause cause, @NotNull DamageSource damageSource,
                                     @NotNull Map<DamageModifier, Double> modifiers, @NotNull Map<DamageModifier, ? extends Function<? super Double, Double>> modifierFunctions,
                                     boolean critical) {
        super(damagee, cause, damageSource, modifiers, modifierFunctions);
        this.damager = damager;
        this.critical = critical;
    }

    /** 치명타(점프 공격)였는가. Furnace 이벤트가 알리지 않아 다리에서는 늘 false. */
    public boolean isCritical() { return critical; }

    @NotNull
    @Override
    public DamageSource getDamageSource() { return super.getDamageSource(); }

    @NotNull
    public Entity getDamager() { return damager; }
}

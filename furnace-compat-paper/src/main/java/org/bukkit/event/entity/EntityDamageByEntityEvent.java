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

    @Deprecated // Paper - add critical damage API
    public EntityDamageByEntityEvent(@NotNull final Entity damager, @NotNull final Entity damagee, @NotNull final DamageCause cause, final double damage) {
        super(damagee, cause, damage);
        this.damager = damager;
        this.critical = false; // Paper - add critical damage API
    }



    @Deprecated // Paper - add critical damage API
    public EntityDamageByEntityEvent(@NotNull final Entity damager, @NotNull final Entity damagee, @NotNull final DamageCause cause, @NotNull final Map<DamageModifier, Double> modifiers, @NotNull final Map<DamageModifier, ? extends Function<? super Double, Double>> modifierFunctions) {
        // Paper start - add critical damage API
        this(damager, damagee, cause, modifiers, modifierFunctions, false);
    }





    /** 치명타(점프 공격)였는가. Furnace 이벤트가 알리지 않아 다리에서는 늘 false. */
    public boolean isCritical() { return critical; }



    @NotNull
    public Entity getDamager() { return damager; }

    public EntityDamageByEntityEvent(@NotNull final Entity damager, @NotNull final Entity damagee, @NotNull final DamageCause cause, @NotNull final Map<DamageModifier, Double> modifiers, @NotNull final Map<DamageModifier, ? extends Function<? super Double, Double>> modifierFunctions, boolean critical) {
        // Paper end
        super(damagee, cause, modifiers, modifierFunctions);
        this.damager = damager;
        // Paper start - add critical damage API
        this.critical = critical;
    }
}

package org.bukkit.event.entity;

import com.google.common.base.Function;
import java.util.Map;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 엔티티가 블록에게 피해를 받기 직전(Paper 1.21.1 모양). 처리기 목록은 EntityDamageEvent 의 것을 나눠 쓴다.
 * 아직 서버가 이 하위 이벤트를 만들지 않는다(블록 피해도 EntityDamageEvent 로 온다) — 피해 원인 블록을 이벤트에 싣는 다리는 후속.
 */
public class EntityDamageByBlockEvent extends EntityDamageEvent {

    private final Block damager;
    private final BlockState damagerState;

    @Deprecated(forRemoval = true)
    public EntityDamageByBlockEvent(@Nullable Block damager, @NotNull Entity damagee, @NotNull DamageCause cause, double damage) {
        this(damager, damager != null ? damager.getState() : null, damagee, cause,
                damager != null ? DamageSource.builder(DamageType.GENERIC).withDamageLocation(damager.getLocation()).build() : DamageSource.builder(DamageType.GENERIC).build(),
                damage);
    }

    public EntityDamageByBlockEvent(@Nullable Block damager, @Nullable BlockState damagerState, @NotNull Entity damagee, @NotNull DamageCause cause,
                                    @NotNull DamageSource damageSource, double damage) {
        super(damagee, cause, damageSource, damage);
        this.damager = damager;
        this.damagerState = damagerState;
    }

    @Deprecated(forRemoval = true)
    public EntityDamageByBlockEvent(@Nullable Block damager, @NotNull Entity damagee, @NotNull DamageCause cause, @NotNull Map<DamageModifier, Double> modifiers,
                                    @NotNull Map<DamageModifier, ? extends Function<? super Double, Double>> modifierFunctions) {
        this(damager, damager != null ? damager.getState() : null, damagee, cause,
                damager != null ? DamageSource.builder(DamageType.GENERIC).withDamageLocation(damager.getLocation()).build() : DamageSource.builder(DamageType.GENERIC).build(),
                modifiers, modifierFunctions);
    }

    public EntityDamageByBlockEvent(@Nullable Block damager, @Nullable BlockState damagerState, @NotNull Entity damagee, @NotNull DamageCause cause,
                                    @NotNull DamageSource damageSource, @NotNull Map<DamageModifier, Double> modifiers,
                                    @NotNull Map<DamageModifier, ? extends Function<? super Double, Double>> modifierFunctions) {
        super(damagee, cause, damageSource, modifiers, modifierFunctions);
        this.damager = damager;
        this.damagerState = damagerState;
    }

    @Nullable
    public Block getDamager() { return damager; }

    @Nullable
    public BlockState getDamagerBlockState() { return damagerState; }
}

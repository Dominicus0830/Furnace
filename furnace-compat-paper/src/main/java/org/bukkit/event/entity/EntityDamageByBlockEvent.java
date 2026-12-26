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


    @Deprecated(forRemoval = true)
    public EntityDamageByBlockEvent(@Nullable Block damager, @NotNull Entity damagee, @NotNull DamageCause cause, double damage) {
        this(damager, damager != null ? damager.getState() : null, damagee, cause,
                damager != null ? DamageSource.builder(DamageType.GENERIC).withDamageLocation(damager.getLocation()).build() : DamageSource.builder(DamageType.GENERIC).build(),
                damage);
    }



    @Deprecated(forRemoval = true)
    public EntityDamageByBlockEvent(@Nullable Block damager, @NotNull Entity damagee, @NotNull DamageCause cause, @NotNull Map<DamageModifier, Double> modifiers,
                                    @NotNull Map<DamageModifier, ? extends Function<? super Double, Double>> modifierFunctions) {
        this(damager, damager != null ? damager.getState() : null, damagee, cause,
                damager != null ? DamageSource.builder(DamageType.GENERIC).withDamageLocation(damager.getLocation()).build() : DamageSource.builder(DamageType.GENERIC).build(),
                modifiers, modifierFunctions);
    }



    @Nullable
    public Block getDamager() { return damager; }

    // Paper start
    /**
    * Get a capture of the block that directly caused
    * the damage, like a bed or respawn anchor. This
    * block state is not placed so {@link org.bukkit.block.BlockState#isPlaced}
    * will be false.
    * <p>
    * Can be null if the block wasn't changed before the event
    *
    * @return the damager block state or null if not applicable
    */
    public @Nullable org.bukkit.block.BlockState getDamagerBlockState() {
        return this.damagerBlockState;
    }

    private final org.bukkit.block.BlockState damagerBlockState;

    @org.jetbrains.annotations.ApiStatus.Internal
    public EntityDamageByBlockEvent(@Nullable final Block damager, @NotNull final Entity damagee, @NotNull final DamageCause cause, final double damage, final @Nullable org.bukkit.block.BlockState damagerBlockState) {
        // Paper end
        super(damagee, cause, damage);
        this.damager = damager;
        this.damagerBlockState = damagerBlockState; // Paper
    }

    @org.jetbrains.annotations.ApiStatus.Internal
    public EntityDamageByBlockEvent(@Nullable final Block damager, @NotNull final Entity damagee, @NotNull final DamageCause cause, @NotNull final Map<DamageModifier, Double> modifiers, @NotNull final Map<DamageModifier, ? extends Function<? super Double, Double>> modifierFunctions, final @Nullable org.bukkit.block.BlockState damagerBlockState) {
        // Paper end
        super(damagee, cause, modifiers, modifierFunctions);
        this.damager = damager;
        this.damagerBlockState = damagerBlockState; // Paper
    }
}

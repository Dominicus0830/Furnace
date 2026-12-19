package org.bukkit.event.entity;

import com.google.common.base.Function;
import com.google.common.base.Functions;
import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableMap;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.bukkit.entity.Entity;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;

/**
 * 엔티티가 피해를 받기 직전(Paper 1.21.1 과 같다). 단계 값(DamageModifier)은 서버가 이벤트 시점에 바닐라 식으로 미리 계산해 담고,
 * 처리기가 바꾼 값은 다리가 서버에 돌려줘 실제 피해에 쓴다(BASE 만 바뀌면 바닐라 계산을 새 값으로 다시, 다른 단계를 직접 바꾸면 Paper 규칙으로 합을 쓴다).
 */
public class EntityDamageEvent extends EntityEvent implements Cancellable {

    private static final HandlerList handlers = new HandlerList();
    private static final DamageModifier[] MODIFIERS = DamageModifier.values();
    private static final Function<? super Double, Double> ZERO = Functions.constant(-0.0);
    private final Map<DamageModifier, Double> modifiers;
    private final Map<DamageModifier, ? extends Function<? super Double, Double>> modifierFunctions;
    private final Map<DamageModifier, Double> originals;
    private boolean cancelled;
    private final DamageCause cause;
    private final DamageSource damageSource;
    /** 처리기가 BASE 아닌 단계를 직접 바꿨는가(setDamage(double) 의 자동 조정은 세지 않는다) — 서버가 Paper 규칙으로 끝낼지 고르는 데 쓴다. */
    private boolean modifiersTouched;
    private boolean adjusting;

    @Deprecated(forRemoval = true)
    public EntityDamageEvent(@NotNull Entity damagee, @NotNull DamageCause cause, double damage) {
        this(damagee, cause, DamageSource.builder(DamageType.GENERIC).build(), damage);
    }

    public EntityDamageEvent(@NotNull Entity damagee, @NotNull DamageCause cause, @NotNull DamageSource damageSource, double damage) {
        this(damagee, cause, damageSource, new EnumMap<>(ImmutableMap.of(DamageModifier.BASE, damage)), new EnumMap<DamageModifier, Function<? super Double, Double>>(ImmutableMap.of(DamageModifier.BASE, ZERO)));
    }

    @Deprecated(forRemoval = true)
    public EntityDamageEvent(@NotNull Entity damagee, @NotNull DamageCause cause, @NotNull Map<DamageModifier, Double> modifiers,
                             @NotNull Map<DamageModifier, ? extends Function<? super Double, Double>> modifierFunctions) {
        this(damagee, cause, DamageSource.builder(DamageType.GENERIC).build(), modifiers, modifierFunctions);
    }

    public EntityDamageEvent(@NotNull Entity damagee, @NotNull DamageCause cause, @NotNull DamageSource damageSource, @NotNull Map<DamageModifier, Double> modifiers,
                             @NotNull Map<DamageModifier, ? extends Function<? super Double, Double>> modifierFunctions) {
        super(damagee);
        Preconditions.checkArgument(modifiers.containsKey(DamageModifier.BASE), "BASE DamageModifier missing");
        Preconditions.checkArgument(!modifiers.containsKey(null), "Cannot have null DamageModifier");
        Preconditions.checkArgument(modifiers.values().stream().allMatch(Objects::nonNull), "Cannot have null modifier values");
        Preconditions.checkArgument(modifiers.keySet().equals(modifierFunctions.keySet()), "Must have a modifier function for each DamageModifier");
        Preconditions.checkArgument(modifierFunctions.values().stream().allMatch(Objects::nonNull), "Cannot have null modifier function");
        this.originals = new EnumMap<>(modifiers);
        this.cause = cause;
        this.modifiers = modifiers;
        this.modifierFunctions = modifierFunctions;
        this.damageSource = damageSource;
    }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancel) { this.cancelled = cancel; }

    public double getOriginalDamage(@NotNull DamageModifier type) throws IllegalArgumentException {
        Preconditions.checkArgument(type != null, "Cannot have null DamageModifier");
        Double damage = originals.get(type);
        return damage != null ? damage : 0.0;
    }

    public void setDamage(@NotNull DamageModifier type, double damage) throws IllegalArgumentException, UnsupportedOperationException {
        Preconditions.checkArgument(type != null, "Cannot have null DamageModifier");
        if (!modifiers.containsKey(type)) throw new UnsupportedOperationException(type + " is not applicable to " + getEntity());
        Double old = modifiers.put(type, damage);
        if (!adjusting && type != DamageModifier.BASE && (old == null || Double.compare(old, damage) != 0)) modifiersTouched = true;
    }

    public double getDamage(@NotNull DamageModifier type) throws IllegalArgumentException {
        Preconditions.checkArgument(type != null, "Cannot have null DamageModifier");
        Double damage = modifiers.get(type);
        return damage == null ? 0.0 : damage;
    }

    public boolean isApplicable(@NotNull DamageModifier type) throws IllegalArgumentException {
        Preconditions.checkArgument(type != null, "Cannot have null DamageModifier");
        return modifiers.containsKey(type);
    }

    public double getDamage() { return getDamage(DamageModifier.BASE); }

    public final double getFinalDamage() {
        double damage = 0.0;
        for (DamageModifier modifier : MODIFIERS) damage += getDamage(modifier);
        return damage;
    }

    /** 받은 피해(BASE)를 바꾸고, 다른 단계는 바닐라 식이 새 값에서 낼 차이만큼 함께 옮긴다(Paper 와 같다). */
    public void setDamage(double damage) {
        boolean outer = !adjusting;
        adjusting = true;
        try {
            double remaining = damage;
            double oldRemaining = getDamage(DamageModifier.BASE);
            for (DamageModifier modifier : MODIFIERS) {
                if (!isApplicable(modifier)) continue;
                Function<? super Double, Double> modifierFunction = modifierFunctions.get(modifier);
                double newVanilla = modifierFunction.apply(remaining);
                double oldVanilla = modifierFunction.apply(oldRemaining);
                double difference = oldVanilla - newVanilla;
                double old = getDamage(modifier);
                if (old > 0.0) setDamage(modifier, Math.max(0.0, old - difference));
                else setDamage(modifier, Math.min(0.0, old - difference));
                remaining += newVanilla;
                oldRemaining += oldVanilla;
            }
            setDamage(DamageModifier.BASE, damage);
        } finally {
            if (outer) adjusting = false;
        }
    }

    @NotNull
    public DamageCause getCause() { return cause; }

    @NotNull
    public DamageSource getDamageSource() { return damageSource; }

    /**
     * 호환 모듈 전용(Paper 에 없음): 처리기가 BASE 아닌 단계를 직접 바꿨으면 단계 값 8칸(DamageModifier 순서, 없는 단계 0), 아니면 null.
     * 서버는 이 값이 있을 때만 Paper 규칙(최종 피해 = 합)으로 피해를 끝낸다.
     */
    @org.jetbrains.annotations.ApiStatus.Internal
    public double[] furnaceModifierOverride() {
        if (!modifiersTouched) return null;
        double[] out = new double[MODIFIERS.length];
        for (DamageModifier m : MODIFIERS) out[m.ordinal()] = getDamage(m);
        return out;
    }

    public enum DamageCause {
        // Paper 1.21.1 순서(ordinal·values() 가 같게)
        KILL, WORLD_BORDER, CONTACT, ENTITY_ATTACK, ENTITY_SWEEP_ATTACK, PROJECTILE, SUFFOCATION, FALL, FIRE, FIRE_TICK, MELTING, LAVA, DROWNING,
        BLOCK_EXPLOSION, ENTITY_EXPLOSION, VOID, LIGHTNING, SUICIDE, STARVATION, POISON, MAGIC, WITHER, FALLING_BLOCK, THORNS,
        DRAGON_BREATH, CUSTOM, FLY_INTO_WALL, HOT_FLOOR, CAMPFIRE, CRAMMING, DRYOUT, FREEZE, SONIC_BOOM
    }

    @NotNull
    @Override
    public HandlerList getHandlers() { return handlers; }

    @NotNull
    public static HandlerList getHandlerList() { return handlers; }

    /**
     * An enum to specify the types of modifier
     *
     * @deprecated This API is responsible for a large number of implementation
     * problems and is in general unsustainable to maintain. It is likely to be
     * removed very soon in a subsequent release. Please see
     * <a href="https://www.spigotmc.org/threads/194446/">this thread</a> for more information.
     */
    @Deprecated
    public enum DamageModifier {
        /**
         * This represents the amount of damage being done, also known as the
         * raw {@link EntityDamageEvent#getDamage()}.
         */
        BASE,
        /**
         * This represents the damage increased by freezing status.
         */
        FREEZING,
        /**
         * This represents the damage reduced by a wearing a helmet when hit
         * by a falling block.
         */
        HARD_HAT,
        /**
         * This represents  the damage reduction caused by blocking, only present for
         * {@link Player Players}.
         */
        BLOCKING,
        /**
         * This represents the damage reduction caused by wearing armor.
         */
        ARMOR,
        /**
         * This represents the damage reduction caused by the Resistance potion effect.
         */
        RESISTANCE,
        /**
         * This represents the damage reduction caused by the combination of:
         * <ul>
         * <li>
         *     Armor enchantments
         * </li><li>
         *     Witch's potion resistance
         * </li>
         * </ul>
         */
        MAGIC,
        /**
         * This represents the damage reduction caused by the absorption potion
         * effect.
         */
        ABSORPTION,
        ;
    }
}

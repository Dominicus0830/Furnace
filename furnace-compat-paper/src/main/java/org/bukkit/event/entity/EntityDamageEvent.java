package org.bukkit.event.entity;

import com.google.common.base.Function;
import com.google.common.base.Functions;
import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableMap;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import org.bukkit.Material;
import org.bukkit.WorldBorder;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.bukkit.entity.Entity;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;

public class EntityDamageEvent extends EntityEvent implements Cancellable {

    private final DamageCause cause;
    private double damage;
    private boolean cancelled;

    private final org.bukkit.damage.DamageSource damageSource;

    @Deprecated(forRemoval = true)
    public EntityDamageEvent(Entity damagee, DamageCause cause, double damage) {
        this(damagee, cause, org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.GENERIC).build(), damage);
    }

    public EntityDamageEvent(Entity damagee, DamageCause cause, org.bukkit.damage.DamageSource damageSource, double damage) {
        super(damagee);
        this.cause = cause;
        this.damage = damage;
        this.damageSource = damageSource;
    }

    /** 피해의 출처(피해 유형·원인 엔티티·직접 엔티티). */
    public org.bukkit.damage.DamageSource getDamageSource() { return damageSource; }

    public double getDamage() { return damage; }

    /** 받은 피해(0 이상). 방어·효과 계산 뒤의 최종 값은 Furnace 의 EntityDamageCalculateEvent 단계가 따로 있다. */
    public void setDamage(double damage) {
        if (!(damage >= 0)) throw new IllegalArgumentException("damage must be at least 0: " + damage);
        this.damage = damage;
    }

    public DamageCause getCause() { return cause; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancel) { this.cancelled = cancel; }

    public enum DamageCause {
        CONTACT, ENTITY_ATTACK, ENTITY_SWEEP_ATTACK, PROJECTILE, SUFFOCATION, FALL, FIRE, FIRE_TICK, MELTING, LAVA, DROWNING,
        BLOCK_EXPLOSION, ENTITY_EXPLOSION, VOID, LIGHTNING, SUICIDE, STARVATION, POISON, MAGIC, WITHER, FALLING_BLOCK, THORNS,
        DRAGON_BREATH, CUSTOM, FLY_INTO_WALL, HOT_FLOOR, CAMPFIRE, CRAMMING, DRYOUT, FREEZE, SONIC_BOOM, KILL, WORLD_BORDER
    }

    private static final HandlerList handlers = new HandlerList();

    @Override
    public HandlerList getHandlers() { return handlers; }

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

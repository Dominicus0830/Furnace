package org.bukkit.entity;

import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
public interface AbstractArrow extends Projectile {

    @Deprecated
    enum PickupRule {
        DISALLOWED,
        ALLOWED,
        CREATIVE_ONLY;
    }

    /**
     * Paper: 줍기 규칙(PickupStatus 와 같은 이름).
     *
     * @deprecated Use {@link #getPickupStatus()}
     */
    @Deprecated
    default PickupRule getPickupRule() {
        return PickupRule.valueOf(this.getPickupStatus().name());
    }

    /**
     * @deprecated Use {@link #setPickupStatus(PickupStatus)}
     */
    @Deprecated
    default void setPickupRule(PickupRule rule) {
        this.setPickupStatus(PickupStatus.valueOf(rule.name()));
    }

    /**
     * Represents the pickup status of this arrow.
     */
    public enum PickupStatus {
        /**
         * The arrow cannot be picked up.
         */
        DISALLOWED,
        /**
         * The arrow can be picked up.
         */
        ALLOWED,
        /**
         * The arrow can only be picked up by players in creative mode.
         */
        CREATIVE_ONLY
    }

    int getKnockbackStrength();

    void setKnockbackStrength(int knockbackStrength);

    double getDamage();

    void setDamage(double damage);

    int getPierceLevel();

    void setPierceLevel(int pierceLevel);

    boolean isCritical();

    void setCritical(boolean critical);

    boolean isInBlock();

    @Nullable Block getAttachedBlock();

    @NotNull PickupStatus getPickupStatus();

    void setPickupStatus(@NotNull PickupStatus status);

    boolean isShotFromCrossbow();

    void setShotFromCrossbow(boolean shotFromCrossbow);

    @NotNull ItemStack getItemStack();

    void setItemStack(@NotNull ItemStack item);

    @NotNull ItemStack getItem();

    void setItem(@NotNull ItemStack item);

    @Nullable ItemStack getWeapon();

    void setWeapon(@NotNull ItemStack item);

    @NotNull org.bukkit.Sound getHitSound();

    void setHitSound(@NotNull org.bukkit.Sound sound);

    int getLifetimeTicks();

    void setLifetimeTicks(int ticks);

    void setShooter(@Nullable org.bukkit.projectiles.ProjectileSource source, boolean resetPickup);

    java.util.List<org.bukkit.block.Block> getAttachedBlocks();
}

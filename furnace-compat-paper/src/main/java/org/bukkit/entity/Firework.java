package org.bukkit.entity;

/** Paper 1.21.1 Firework. */
public interface Firework extends Projectile {

    @org.jetbrains.annotations.NotNull
    org.bukkit.inventory.meta.FireworkMeta getFireworkMeta();

    void setFireworkMeta(@org.jetbrains.annotations.NotNull org.bukkit.inventory.meta.FireworkMeta meta);

    boolean setAttachedTo(@org.jetbrains.annotations.Nullable LivingEntity entity);

    @org.jetbrains.annotations.Nullable
    LivingEntity getAttachedTo();

    @Deprecated(forRemoval = true)
    boolean setLife(int ticks);

    @Deprecated(forRemoval = true)
    int getLife();

    @Deprecated(forRemoval = true)
    boolean setMaxLife(int ticks);

    @Deprecated(forRemoval = true)
    int getMaxLife();

    void detonate();

    boolean isDetonated();

    boolean isShotAtAngle();

    void setShotAtAngle(boolean shotAtAngle);

    @org.jetbrains.annotations.Nullable
    java.util.UUID getSpawningEntity();

    @org.jetbrains.annotations.Nullable
    @Deprecated
    default LivingEntity getBoostedEntity() { return getAttachedTo(); }

    @org.jetbrains.annotations.NotNull
    org.bukkit.inventory.ItemStack getItem();

    void setItem(@org.jetbrains.annotations.Nullable org.bukkit.inventory.ItemStack itemStack);

    int getTicksFlown();

    void setTicksFlown(int ticks);

    int getTicksToDetonate();

    void setTicksToDetonate(int ticks);
}

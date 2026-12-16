package org.bukkit.entity;

public interface Trident extends AbstractArrow, ThrowableProjectile {


    int getLoyaltyLevel();

    void setLoyaltyLevel(int loyaltyLevel);

    boolean hasGlint();

    void setGlint(boolean glint);

    boolean hasDealtDamage();

    void setHasDealtDamage(boolean hasDealtDamage);
}

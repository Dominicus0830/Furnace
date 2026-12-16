package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;

public interface AbstractHorse extends Vehicle, org.bukkit.inventory.InventoryHolder, Tameable {


    int getDomestication();

    void setDomestication(int level);

    int getMaxDomestication();

    void setMaxDomestication(int level);

    double getJumpStrength();

    void setJumpStrength(double strength);

    boolean isEatingGrass();

    void setEatingGrass(boolean eatingGrass);

    boolean isEatingHaystack();

    void setEatingHaystack(boolean eatingHaystack);

    boolean isEating();

    void setEating(boolean eating);

    boolean isRearing();

    void setRearing(boolean rearing);

    @NotNull Horse.Variant getVariant();

    @Deprecated
    void setVariant(@NotNull Horse.Variant variant);

    @Override
    @NotNull org.bukkit.inventory.AbstractHorseInventory getInventory();
}

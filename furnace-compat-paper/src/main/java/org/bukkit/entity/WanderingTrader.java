package org.bukkit.entity;

import org.bukkit.Location;
import org.jetbrains.annotations.Nullable;

public interface WanderingTrader extends AbstractVillager {


    int getDespawnDelay();

    void setDespawnDelay(int despawnDelay);

    @Nullable Location getWanderingTowards();

    void setWanderingTowards(@Nullable Location location);

    boolean canDrinkPotion();

    void setCanDrinkPotion(boolean drinkPotion);

    boolean canDrinkMilk();

    void setCanDrinkMilk(boolean drinkMilk);
}

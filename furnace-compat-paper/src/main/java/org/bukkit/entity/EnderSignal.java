package org.bukkit.entity;

import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/** Paper 1.21.1 EnderSignal. */
public interface EnderSignal extends Entity {

    @NotNull
    public Location getTargetLocation();

    public void setTargetLocation(@NotNull Location location);

    public void setTargetLocation(@NotNull Location location, boolean update);

    public boolean getDropItem();

    public void setDropItem(boolean shouldDropItem);

    @NotNull
    public ItemStack getItem();

    public void setItem(ItemStack item);

    public int getDespawnTimer();

    public void setDespawnTimer(int timer);
}

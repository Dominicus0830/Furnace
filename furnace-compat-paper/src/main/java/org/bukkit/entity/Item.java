package org.bukkit.entity;

import java.util.UUID;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Paper 1.21.1 Item(떨어진 아이템). */
public interface Item extends Entity, io.papermc.paper.entity.Frictional {

    @NotNull
    public ItemStack getItemStack();

    public void setItemStack(@NotNull ItemStack stack);

    public int getPickupDelay();

    public void setPickupDelay(int delay);

    public void setUnlimitedLifetime(boolean unlimited);

    public boolean isUnlimitedLifetime();

    public void setOwner(@Nullable UUID owner);

    @Nullable
    public UUID getOwner();

    public void setThrower(@Nullable UUID uuid);

    @Nullable
    public UUID getThrower();

    public boolean canMobPickup();

    public void setCanMobPickup(boolean canMobPickup);

    public boolean canPlayerPickup();

    public void setCanPlayerPickup(boolean canPlayerPickup);

    public boolean willAge();

    public void setWillAge(boolean willAge);

    public int getHealth();

    public void setHealth(int health);
}

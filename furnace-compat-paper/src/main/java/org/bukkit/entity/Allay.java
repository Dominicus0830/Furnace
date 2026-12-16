package org.bukkit.entity;

import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Allay extends Creature, org.bukkit.inventory.InventoryHolder {


    boolean canDuplicate();

    void setCanDuplicate(boolean canDuplicate);

    long getDuplicationCooldown();

    void setDuplicationCooldown(long cooldownTicks);

    void resetDuplicationCooldown();

    boolean isDancing();

    void startDancing(@NotNull Location jukebox);

    void startDancing();

    void stopDancing();

    @NotNull Allay duplicateAllay();

    @Nullable Location getJukebox();
}

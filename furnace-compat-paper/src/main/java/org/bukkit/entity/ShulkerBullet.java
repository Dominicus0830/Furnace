package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.bukkit.inventory.ItemStack;

public interface ShulkerBullet extends Projectile {


    @Nullable org.bukkit.entity.Entity getTarget();

    void setTarget(@Nullable org.bukkit.entity.Entity target);

    @NotNull org.bukkit.util.Vector getTargetDelta();

    void setTargetDelta(@NotNull org.bukkit.util.Vector vector);

    @Nullable org.bukkit.block.BlockFace getCurrentMovementDirection();

    void setCurrentMovementDirection(@Nullable org.bukkit.block.BlockFace face);

    int getFlightSteps();

    void setFlightSteps(int steps);
}

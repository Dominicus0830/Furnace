package com.destroystokyo.paper.event.entity;

import org.bukkit.event.Cancellable;
import org.jetbrains.annotations.NotNull;

import org.bukkit.entity.Slime;
import org.jetbrains.annotations.ApiStatus;

/**
 * Fired when a Slime decides to change its facing direction.
 * <p>
 * This event does not fire for the entity's actual movement. Only when it
 * is choosing to change direction.
 */
public class SlimeChangeDirectionEvent extends SlimePathfindEvent {

    private float yaw;

    @ApiStatus.Internal
    public SlimeChangeDirectionEvent(final Slime slime, final float yaw) {
        super(slime);
        this.yaw = yaw;
    }

    /**
     * Get the new chosen yaw
     *
     * @return Chosen yaw
     */
    public float getNewYaw() {
        return yaw;
    }

    /**
     * Set the new chosen yaw
     *
     * @param yaw Chosen yaw
     */
    public void setNewYaw(final float yaw) {
        this.yaw = yaw;
    }
}

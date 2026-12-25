package io.papermc.paper.entity;

import org.bukkit.Location;
import org.bukkit.event.player.PlayerTeleportEvent;

/**
 * Represents a flag that can be set on teleportation that may
 * slightly modify the behavior.
 *
 * @see EntityState
 * @see Relative
 */
public sealed interface TeleportFlag permits TeleportFlag.EntityState, TeleportFlag.Relative {

    /**
     * Note: These flags only work on {@link org.bukkit.entity.Player} entities.
     * <p>
     * Represents coordinates in a teleportation that should be handled relatively.
     * <p>
     * Coordinates of the location that the client should handle as relative teleportation
     * Relative teleportation flags are only used client side, and cause the player to not lose velocity in that
     * specific coordinate. The location of the teleportation will not change.
     *
     * @see org.bukkit.entity.Player#teleport(Location, PlayerTeleportEvent.TeleportCause, TeleportFlag...)
     */
    enum Relative implements TeleportFlag {
        /**
         * Represents the player's velocity on the X axis.
         */
        VELOCITY_X,
        /**
         * Represents the player's velocity on the Y axis.
         */
        VELOCITY_Y,
        /**
         * Represents the player's velocity on the Z axis.
         */
        VELOCITY_Z,
        /**
         * Represents the player's velocity rotation: the velocity is rotated by the change of the player's yaw and pitch.
         */
        VELOCITY_ROTATION;

        /** @deprecated Use {@link #VELOCITY_X}. */
        @Deprecated
        public static final Relative X = VELOCITY_X;
        /** @deprecated Use {@link #VELOCITY_Y}. */
        @Deprecated
        public static final Relative Y = VELOCITY_Y;
        /** @deprecated Use {@link #VELOCITY_Z}. */
        @Deprecated
        public static final Relative Z = VELOCITY_Z;
        /** @deprecated Use {@link #VELOCITY_ROTATION}. */
        @Deprecated
        public static final Relative YAW = VELOCITY_ROTATION;
        /** @deprecated Use {@link #VELOCITY_ROTATION}. */
        @Deprecated
        public static final Relative PITCH = VELOCITY_ROTATION;
    }

    /**
     * Represents flags that effect the entity's state on
     * teleportation.
     */
    enum EntityState implements TeleportFlag {
        /**
         * If all passengers should not be required to be removed prior to teleportation.
         * <p>
         * Note:
         * Teleporting to a different world with this flag present while the entity has entities riding it
         * will cause this teleportation to return false and not occur.
         */
        RETAIN_PASSENGERS,
        /**
         * If the entity should not be dismounted if they are riding another entity.
         * <p>
         * Note:
         * Teleporting to a different world with this flag present while this entity is riding another entity will
         * cause this teleportation to return false and not occur.
         */
        RETAIN_VEHICLE,
        /**
         * Indicates that a player should not have their current open inventory closed when teleporting.
         * <p>
         * Note:
         * This option will be ignored when teleported to a different world.
         */
        RETAIN_OPEN_INVENTORY;
    }

}

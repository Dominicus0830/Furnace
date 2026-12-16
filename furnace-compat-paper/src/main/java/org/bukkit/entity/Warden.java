package org.bukkit.entity;

import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
public interface Warden extends Monster {

    public enum AngerLevel {

        /**
         * Anger level 0-39.
         */
        CALM,
        /**
         * Anger level 40-79.
         */
        AGITATED,
        /**
         * Anger level 80 or above.
         */
        ANGRY;
    }

    int getAnger();

    int getAnger(@NotNull Entity entity);

    int getHighestAnger();

    void increaseAnger(@NotNull Entity entity, int increase);

    void setAnger(@NotNull Entity entity, int anger);

    void clearAnger(@NotNull Entity entity);

    @Nullable LivingEntity getEntityAngryAt();

    void setDisturbanceLocation(@NotNull Location location);

    @NotNull AngerLevel getAngerLevel();
}

package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
public interface Wither extends Monster, Boss, com.destroystokyo.paper.entity.RangedEntity {

    /**
     * Represents one of the Wither's heads.
     */
    enum Head {

        CENTER,
        LEFT,
        RIGHT
    }

    @Nullable LivingEntity getTarget(@NotNull Head head);

    void setTarget(@NotNull Head head, @Nullable LivingEntity livingEntity);

    int getInvulnerableTicks();

    void setInvulnerableTicks(int ticks);

    @Deprecated
    int getInvulnerabilityTicks();

    @Deprecated
    void setInvulnerabilityTicks(int ticks);

    void enterInvulnerabilityPhase();

    boolean isCharged();

    boolean canTravelThroughPortals();

    void setCanTravelThroughPortals(boolean value);
}

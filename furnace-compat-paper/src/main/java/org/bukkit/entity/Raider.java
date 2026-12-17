package org.bukkit.entity;

import org.bukkit.Raid;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Paper 1.21.1 Raider. */
public interface Raider extends Monster {

    void setRaid(@Nullable Raid raid);

    @Nullable
    Raid getRaid();

    int getWave();

    void setWave(int wave);

    @Nullable
    Block getPatrolTarget();

    void setPatrolTarget(@Nullable Block block);

    boolean isPatrolLeader();

    void setPatrolLeader(boolean leader);

    boolean isCanJoinRaid();

    void setCanJoinRaid(boolean join);

    int getTicksOutsideRaid();

    void setTicksOutsideRaid(int ticks);

    boolean isCelebrating();

    void setCelebrating(boolean celebrating);

    @NotNull
    Sound getCelebrationSound();
}

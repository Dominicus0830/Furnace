package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Paper 1.21.1 TNTPrimed. */
public interface TNTPrimed extends Explosive {

    public void setFuseTicks(int fuseTicks);

    public int getFuseTicks();

    @Nullable
    public Entity getSource();

    public void setSource(@Nullable Entity source);

    void setBlockData(@NotNull org.bukkit.block.data.BlockData data);

    @NotNull
    org.bukkit.block.data.BlockData getBlockData();
}

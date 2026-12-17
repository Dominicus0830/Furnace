package org.bukkit.entity;

import org.bukkit.Location;
import org.jetbrains.annotations.Nullable;

/** Paper 1.21.1 EnderCrystal. */
public interface EnderCrystal extends Entity {

    public boolean isShowingBottom();

    public void setShowingBottom(boolean showing);

    @Nullable
    public Location getBeamTarget();

    public void setBeamTarget(@Nullable Location location);
}

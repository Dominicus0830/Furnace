package org.bukkit.block;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

/** Paper 1.21.1 SculkShrieker. */
public interface SculkShrieker extends TileState {

    int getWarningLevel();

    void setWarningLevel(int level);

    void tryShriek(@Nullable Player player);
}

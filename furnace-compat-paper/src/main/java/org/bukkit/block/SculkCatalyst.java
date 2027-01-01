package org.bukkit.block;

import org.jetbrains.annotations.NotNull;

/** Paper 1.21.1 SculkCatalyst. */
public interface SculkCatalyst extends TileState {

    void bloom(@NotNull Block block, int charge);

    void bloom(@NotNull io.papermc.paper.math.Position position, int charge);
}

package org.bukkit.material;

import org.bukkit.block.BlockFace;
import org.jetbrains.annotations.NotNull;

/** Paper API org.bukkit.material.Directional 복사 — 방향이 있는 구식 재료 데이터. */
public interface Directional {

    /** Sets the direction that this block is facing in. */
    public void setFacingDirection(@NotNull BlockFace face);

    /** Gets the direction this block is facing. */
    @NotNull
    public BlockFace getFacing();
}

package org.bukkit.material;

import org.bukkit.block.BlockFace;
import org.jetbrains.annotations.NotNull;

/** Paper API org.bukkit.material.Attachable 복사 — 다른 블록에 붙는 재료 데이터. */
public interface Attachable extends Directional {

    /** Gets the face that this block is attached on. */
    @NotNull
    public BlockFace getAttachedFace();
}

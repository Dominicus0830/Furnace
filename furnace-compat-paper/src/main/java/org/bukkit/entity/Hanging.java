package org.bukkit.entity;

import org.bukkit.block.BlockFace;
import org.bukkit.material.Attachable;
import org.jetbrains.annotations.NotNull;

/** Paper 1.21.1 Hanging: 블록 면에 걸리는 엔티티(액자·그림·끈 매듭). */
public interface Hanging extends Entity, Attachable {

    /** Sets the direction of the hanging entity, potentially overriding rules of placement. Note that if the result is not valid the object would normally drop as an item. */
    public boolean setFacingDirection(@NotNull BlockFace face, boolean force);
}

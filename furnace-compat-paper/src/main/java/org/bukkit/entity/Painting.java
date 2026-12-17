package org.bukkit.entity;

import org.bukkit.Art;
import org.jetbrains.annotations.NotNull;

/** Paper 1.21.1 Painting. */
public interface Painting extends Hanging {

    /** Gets the art on this painting. */
    @NotNull
    public Art getArt();

    /** Sets the art on this painting. */
    public boolean setArt(@NotNull Art art);

    /** Sets the art on this painting; with force, the art is set even if it does not fit. */
    public boolean setArt(@NotNull Art art, boolean force);
}

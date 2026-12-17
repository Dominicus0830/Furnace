package org.bukkit.entity;

import org.bukkit.Rotation;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Paper 1.21.1 ItemFrame. */
public interface ItemFrame extends Hanging {

    /** Get the item in this frame. */
    @NotNull
    public ItemStack getItem();

    /** Set the item in this frame. */
    public void setItem(@Nullable ItemStack item);

    /** Set the item in this frame, optionally playing the add-item sound. */
    public void setItem(@Nullable ItemStack item, boolean playSound);

    /** Get the chance of the item being dropped upon this frame's destruction. */
    float getItemDropChance();

    /** Set the chance of the item being dropped upon this frame's destruction. */
    void setItemDropChance(float chance);

    /** Get the rotation of the frame's item. */
    @NotNull
    public Rotation getRotation();

    /** Set the rotation of the frame's item. */
    public void setRotation(@NotNull Rotation rotation) throws IllegalArgumentException;

    /** Check if this frame is visible. */
    boolean isVisible();

    /** Set if this frame is visible. */
    void setVisible(boolean visible);

    /** Check if this frame is fixed. */
    boolean isFixed();

    /** Set if this frame is fixed. */
    void setFixed(boolean fixed);
}

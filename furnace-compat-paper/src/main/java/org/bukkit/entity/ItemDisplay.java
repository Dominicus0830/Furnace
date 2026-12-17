package org.bukkit.entity;

import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
/** Paper 1.21.1 ItemDisplay 의 형(종류 가르기용). 메서드는 아직 없다. */
public interface ItemDisplay extends Display {

    /** Gets the displayed item stack. */
    @Nullable
    ItemStack getItemStack();

    void setItemStack(@Nullable ItemStack item);

    /** Gets the item display transform. */
    @NotNull
    ItemDisplayTransform getItemDisplayTransform();

    void setItemDisplayTransform(@NotNull ItemDisplayTransform display);

    /**
     * Represents the item model transform to be applied to the displayed item.
     */
    public enum ItemDisplayTransform {

        NONE,
        THIRDPERSON_LEFTHAND,
        THIRDPERSON_RIGHTHAND,
        FIRSTPERSON_LEFTHAND,
        FIRSTPERSON_RIGHTHAND,
        HEAD,
        GUI,
        GROUND,
        FIXED;
    }
}

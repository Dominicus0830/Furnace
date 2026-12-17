package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import org.jetbrains.annotations.NotNull;
public interface Llama extends ChestedHorse, com.destroystokyo.paper.entity.RangedEntity {

    /**
     * Represents the base color that the llama has.
     */
    public enum Color {

        /**
         * A cream-colored llama.
         */
        CREAMY,
        /**
         * A white llama.
         */
        WHITE,
        /**
         * A brown llama.
         */
        BROWN,
        /**
         * A gray llama.
         */
        GRAY;
    }

    @NotNull Color getColor();

    void setColor(@NotNull Color color);

    int getStrength();

    void setStrength(int strength);

    boolean inCaravan();

    boolean hasCaravanTail();

    void joinCaravan(@NotNull Llama llama);

    void leaveCaravan();

    @Nullable Llama getCaravanHead();

    @Nullable Llama getCaravanTail();

    @Override
    @NotNull org.bukkit.inventory.LlamaInventory getInventory();
}

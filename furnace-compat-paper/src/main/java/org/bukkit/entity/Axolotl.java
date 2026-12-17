package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;
public interface Axolotl extends Animals, io.papermc.paper.entity.Bucketable {

    /**
     * Represents the variant of a axolotl - ie its color.
     */
    public enum Variant {

        /**
         * Leucistic (pink) axolotl.
         */
        LUCY,
        /**
         * Brown axolotl.
         */
        WILD,
        /**
         * Gold axolotl.
         */
        GOLD,
        /**
         * Cyan axolotl.
         */
        CYAN,
        /**
         * Blue axolotl.
         */
        BLUE;
    }

    boolean isPlayingDead();

    void setPlayingDead(boolean playingDead);

    @org.jetbrains.annotations.NotNull Variant getVariant();

    void setVariant(@org.jetbrains.annotations.NotNull Variant variant);
}

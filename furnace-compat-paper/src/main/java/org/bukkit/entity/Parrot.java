package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;
public interface Parrot extends Tameable, Sittable {

    /**
     * Represents the variant of a parrot - ie its color.
     */
    public enum Variant {
        /**
         * Classic parrot - red with colored wingtips.
         */
        RED,
        /**
         * Royal blue colored parrot.
         */
        BLUE,
        /**
         * Green colored parrot.
         */
        GREEN,
        /**
         * Cyan colored parrot.
         */
        CYAN,
        /**
         * Gray colored parrot.
         */
        GRAY;
    }

    Variant getVariant();

    void setVariant(Variant variant);
}

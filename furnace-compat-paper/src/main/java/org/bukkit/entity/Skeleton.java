package org.bukkit.entity;

public interface Skeleton extends AbstractSkeleton {

    /**
     * A legacy enum that defines the different variances of skeleton-like
     * entities on the server.
     *
     * @deprecated classes are different types. This interface only remains in
     *     the Skeleton interface to preserve backwards compatibility.
     */
    @Deprecated
    public enum SkeletonType {

        /**
         * Standard skeleton type.
         */
        NORMAL,
        /**
         * Wither skeleton. Generally found in Nether fortresses.
         */
        WITHER,
        /**
         * Stray skeleton. Generally found in ice biomes. Shoots tipped arrows.
         */
        STRAY,
        /**
         * Bogged skeleton.
         */
        BOGGED;
    }

    int inPowderedSnowTime();

    boolean isConverting();

    int getConversionTime();

    void setConversionTime(int time);
}

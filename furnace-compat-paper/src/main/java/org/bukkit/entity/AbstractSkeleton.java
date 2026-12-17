package org.bukkit.entity;

public interface AbstractSkeleton extends Monster, com.destroystokyo.paper.entity.RangedEntity {


    @Deprecated
    @org.jetbrains.annotations.NotNull Skeleton.SkeletonType getSkeletonType();

    @Deprecated
    void setSkeletonType(@org.jetbrains.annotations.NotNull Skeleton.SkeletonType type);

    boolean shouldBurnInDay();

    void setShouldBurnInDay(boolean shouldBurnInDay);
}

package org.bukkit.craftbukkit.entity;

/** WITHER_SKELETON 의 감싸개(Paper CraftWitherSkeleton 이름·상위). */
public class CraftWitherSkeleton extends org.bukkit.craftbukkit.entity.CraftAbstractSkeleton implements org.bukkit.entity.WitherSkeleton {

    public CraftWitherSkeleton(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    @Override public org.bukkit.entity.Skeleton.SkeletonType getSkeletonType() { return org.bukkit.entity.Skeleton.SkeletonType.WITHER; }
}

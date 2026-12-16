package org.bukkit.craftbukkit.entity;

/** BOGGED 의 감싸개(Paper CraftBogged 이름·상위). */
public class CraftBogged extends org.bukkit.craftbukkit.entity.CraftAbstractSkeleton implements org.bukkit.entity.Bogged {

    public CraftBogged(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    @Override public org.bukkit.entity.Skeleton.SkeletonType getSkeletonType() { return org.bukkit.entity.Skeleton.SkeletonType.BOGGED; }
}

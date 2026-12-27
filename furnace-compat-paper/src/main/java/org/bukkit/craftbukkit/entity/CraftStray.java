package org.bukkit.craftbukkit.entity;

/** STRAY 의 감싸개(Paper CraftStray 이름·상위). */
public class CraftStray extends org.bukkit.craftbukkit.entity.CraftAbstractSkeleton implements org.bukkit.entity.Stray {

    public CraftStray(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftStray(server, entity)}. */
    public CraftStray(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.Stray entity) { super(server, entity); }

    @Override public org.bukkit.entity.Skeleton.SkeletonType getSkeletonType() { return org.bukkit.entity.Skeleton.SkeletonType.STRAY; }
}

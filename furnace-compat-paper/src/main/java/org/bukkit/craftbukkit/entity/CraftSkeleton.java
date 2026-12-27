package org.bukkit.craftbukkit.entity;

import org.domi.furnace.compat.paper.EntityStates;

import org.domi.furnace.api.entity.MobState;

/** SKELETON 의 감싸개(Paper CraftSkeleton 이름·상위). */
public class CraftSkeleton extends org.bukkit.craftbukkit.entity.CraftAbstractSkeleton implements org.bukkit.entity.Skeleton {

    public CraftSkeleton(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftSkeleton(server, entity)}. */
    public CraftSkeleton(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.Skeleton entity) { super(server, entity); }

    private static final Class<MobState> M = MobState.class;

    @Override public org.bukkit.entity.Skeleton.SkeletonType getSkeletonType() { return org.bukkit.entity.Skeleton.SkeletonType.NORMAL; }

    @Override public int inPowderedSnowTime() { return EntityStates.read(furnaceHandle(), M, MobState::skeletonInPowderedSnowTime, 0, "Skeleton#inPowderedSnowTime"); }

    @Override public boolean isConverting() { return EntityStates.read(furnaceHandle(), M, MobState::skeletonConverting, false, "Skeleton#isConverting"); }

    @Override
    public int getConversionTime() {
        com.google.common.base.Preconditions.checkState(isConverting(), "Entity is not converting");
        return EntityStates.read(furnaceHandle(), M, MobState::skeletonConversionTime, 0, "Skeleton#getConversionTime");
    }

    @Override public void setConversionTime(int time) { EntityStates.write(furnaceHandle(), M, s -> s.setSkeletonConversionTime(time), "Skeleton#setConversionTime"); }
}

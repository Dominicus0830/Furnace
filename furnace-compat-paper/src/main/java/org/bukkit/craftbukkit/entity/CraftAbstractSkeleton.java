package org.bukkit.craftbukkit.entity;

import org.domi.furnace.compat.paper.EntityStates;

import org.domi.furnace.api.entity.MobState;

/** Paper 1.21.1 CraftAbstractSkeleton 와 같은 자리의 중간 계층(T-264). */
public abstract class CraftAbstractSkeleton extends org.bukkit.craftbukkit.entity.CraftMonster implements org.bukkit.entity.AbstractSkeleton, com.destroystokyo.paper.entity.CraftRangedEntity {

    protected CraftAbstractSkeleton(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftAbstractSkeleton(server, entity)}. */
    public CraftAbstractSkeleton(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.AbstractSkeleton entity) { super(server, entity); }

    private static final Class<MobState> M = MobState.class;

    @Override public void setSkeletonType(org.bukkit.entity.Skeleton.SkeletonType type) { throw new UnsupportedOperationException("Not supported."); }

    @Override public boolean shouldBurnInDay() { return EntityStates.read(furnaceHandle(), M, MobState::skeletonShouldBurnInDay, true, "AbstractSkeleton#shouldBurnInDay"); }

    @Override public void setShouldBurnInDay(boolean shouldBurnInDay) { EntityStates.write(furnaceHandle(), M, s -> s.setSkeletonShouldBurnInDay(shouldBurnInDay), "AbstractSkeleton#setShouldBurnInDay"); }
}

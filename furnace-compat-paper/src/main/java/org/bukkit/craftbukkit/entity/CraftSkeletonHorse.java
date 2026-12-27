package org.bukkit.craftbukkit.entity;

/** SKELETON_HORSE 의 감싸개(Paper CraftSkeletonHorse 이름·상위). */
public class CraftSkeletonHorse extends org.bukkit.craftbukkit.entity.CraftAbstractHorse implements org.bukkit.entity.SkeletonHorse {

    public CraftSkeletonHorse(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftSkeletonHorse(server, entity)}. */
    public CraftSkeletonHorse(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.horse.SkeletonHorse entity) { super(server, entity); }

    private static final Class<org.domi.furnace.api.entity.MobState> M = org.domi.furnace.api.entity.MobState.class;

    @Override public boolean isTrap() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::skeletonHorseTrap, false, "SkeletonHorse#isTrap"); }

    @Override public void setTrap(boolean trap) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setSkeletonHorseTrap(trap), "SkeletonHorse#setTrap"); }

    @Override public boolean isTrapped() { return isTrap(); }

    @Override public void setTrapped(boolean trapped) { setTrap(trapped); }

    @Override public int getTrapTime() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::skeletonHorseTrapTime, 0, "SkeletonHorse#getTrapTime"); }

    @Override public void setTrapTime(int trapTime) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setSkeletonHorseTrapTime(trapTime), "SkeletonHorse#setTrapTime"); }
}

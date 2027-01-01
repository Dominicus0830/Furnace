package org.bukkit.craftbukkit.entity;

/** BOGGED 의 감싸개(Paper CraftBogged 이름·상위). */
public class CraftBogged extends org.bukkit.craftbukkit.entity.CraftAbstractSkeleton implements org.bukkit.entity.Bogged, io.papermc.paper.entity.PaperShearable {

    public CraftBogged(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftBogged(server, entity)}. */
    public CraftBogged(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.Bogged entity) { super(server, entity); }

    @Override public org.bukkit.entity.Skeleton.SkeletonType getSkeletonType() { return org.bukkit.entity.Skeleton.SkeletonType.BOGGED; }

    @Override
    public boolean isSheared() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), org.domi.furnace.api.entity.MobState.class, org.domi.furnace.api.entity.MobState::shearSheared, false, "Shearable#isSheared"); }

    @Override
    public void setSheared(boolean flag) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), org.domi.furnace.api.entity.MobState.class, s -> s.setShearSheared(flag), "Shearable#setSheared"); }
}

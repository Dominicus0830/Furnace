package org.bukkit.craftbukkit.entity;

/** ENDER_DRAGON 의 감싸개(Paper CraftEnderDragon 이름·상위). */
public class CraftEnderDragon extends org.bukkit.craftbukkit.entity.CraftMob implements org.bukkit.entity.EnderDragon, org.bukkit.craftbukkit.entity.CraftEnemy {

    public CraftEnderDragon(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    private static final Class<org.domi.furnace.api.entity.MobState> M = org.domi.furnace.api.entity.MobState.class;

    @Override public org.bukkit.entity.EnderDragon.Phase getPhase() { return org.bukkit.entity.EnderDragon.Phase.values()[org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::dragonPhase, 0, "EnderDragon#getPhase")]; }

    @Override
    public void setPhase(org.bukkit.entity.EnderDragon.Phase phase) {
        int id = phase.ordinal();
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setDragonPhase(id), "EnderDragon#setPhase");
    }

    @Override public int getDeathAnimationTicks() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::dragonDeathTicks, 0, "EnderDragon#getDeathAnimationTicks"); }

    @Override
    public org.bukkit.Location getPodium() {
        org.domi.furnace.api.world.BlockPos p = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::dragonPodium, null, "EnderDragon#getPodium");
        return new org.bukkit.Location(getWorld(), p.x(), p.y(), p.z());
    }

    @Override
    public void setPodium(org.bukkit.Location location) {
        org.domi.furnace.api.world.BlockPos p = null;
        if (location != null) {
            if (!location.getWorld().equals(getWorld())) throw new IllegalArgumentException("You cannot set a podium in a different world to where the dragon is");
            p = new org.domi.furnace.api.world.BlockPos(location.getBlockX(), location.getBlockY(), location.getBlockZ());
        }
        org.domi.furnace.api.world.BlockPos fp = p;
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setDragonPodium(fp), "EnderDragon#setPodium");
    }
}

package org.bukkit.craftbukkit.entity;

/** SNIFFER 의 감싸개(Paper CraftSniffer 이름·상위). */
public class CraftSniffer extends org.bukkit.craftbukkit.entity.CraftAnimals implements org.bukkit.entity.Sniffer {

    public CraftSniffer(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftSniffer(server, entity)}. */
    public CraftSniffer(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.sniffer.Sniffer entity) { super(server, entity); }

    private static final Class<org.domi.furnace.api.entity.MobState> M = org.domi.furnace.api.entity.MobState.class;

    private org.bukkit.Location loc(org.domi.furnace.api.world.BlockPos p) { return new org.bukkit.Location(getWorld(), p.x(), p.y(), p.z()); }

    private static org.domi.furnace.api.world.BlockPos pos(org.bukkit.Location l) { return new org.domi.furnace.api.world.BlockPos(l.getBlockX(), l.getBlockY(), l.getBlockZ()); }

    @Override
    public java.util.Collection<org.bukkit.Location> getExploredLocations() {
        java.util.List<org.domi.furnace.api.world.BlockPos> list = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::snifferExplored, java.util.List.<org.domi.furnace.api.world.BlockPos>of(), "Sniffer#getExploredLocations");
        java.util.List<org.bukkit.Location> out = new java.util.ArrayList<>();
        for (var p : list) out.add(loc(p));
        return out;
    }

    @Override
    public void removeExploredLocation(org.bukkit.Location location) {
        com.google.common.base.Preconditions.checkArgument(location != null, "location cannot be null");
        org.domi.furnace.api.world.BlockPos p = pos(location);
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.snifferRemoveExplored(p), "Sniffer#removeExploredLocation");
    }

    @Override
    public void addExploredLocation(org.bukkit.Location location) {
        com.google.common.base.Preconditions.checkArgument(location != null, "location cannot be null");
        com.google.common.base.Preconditions.checkArgument(location.getWorld() == getWorld(), "location cannot be in a different world");
        org.domi.furnace.api.world.BlockPos p = pos(location);
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.snifferAddExplored(p), "Sniffer#addExploredLocation");
    }

    @Override public org.bukkit.entity.Sniffer.State getState() { return org.bukkit.entity.Sniffer.State.values()[org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::snifferState, 0, "Sniffer#getState")]; }

    @Override
    public void setState(org.bukkit.entity.Sniffer.State state) {
        com.google.common.base.Preconditions.checkArgument(state != null, "state cannot be null");
        int id = state.ordinal();
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setSnifferState(id), "Sniffer#setState");
    }

    @Override
    public org.bukkit.Location findPossibleDigLocation() {
        org.domi.furnace.api.world.BlockPos p = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::snifferDigLocation, null, "Sniffer#findPossibleDigLocation");
        return p == null ? null : loc(p);
    }

    @Override public boolean canDig() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::snifferCanDig, false, "Sniffer#canDig"); }
}

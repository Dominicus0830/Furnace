package org.bukkit.craftbukkit.entity;

/** END_CRYSTAL 의 감싸개(Paper CraftEnderCrystal 이름·상위). */
public class CraftEnderCrystal extends org.bukkit.craftbukkit.entity.CraftEntity implements org.bukkit.entity.EnderCrystal {

    private static final Class<org.domi.furnace.api.entity.ObjectState> O = org.domi.furnace.api.entity.ObjectState.class;

    public CraftEnderCrystal(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftEnderCrystal(server, entity)}. */
    public CraftEnderCrystal(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.boss.enderdragon.EndCrystal entity) { super(server, entity); }

    @Override public boolean isShowingBottom() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), O, org.domi.furnace.api.entity.ObjectState::crystalShowBottom, true, "EnderCrystal#isShowingBottom"); }

    @Override public void setShowingBottom(boolean showing) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), O, s -> s.setCrystalShowBottom(showing), "EnderCrystal#setShowingBottom"); }

    @Override
    public org.bukkit.Location getBeamTarget() {
        org.domi.furnace.api.world.BlockPos p = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), O, org.domi.furnace.api.entity.ObjectState::crystalBeamTarget, null, "EnderCrystal#getBeamTarget");
        return p == null ? null : new org.bukkit.Location(getWorld(), p.x(), p.y(), p.z());
    }

    @Override
    public void setBeamTarget(org.bukkit.Location location) {
        org.domi.furnace.api.world.BlockPos p = null;
        if (location != null) {
            if (location.getWorld() != getWorld()) throw new IllegalArgumentException("Cannot set beam target location to different world");
            p = new org.domi.furnace.api.world.BlockPos(location.getBlockX(), location.getBlockY(), location.getBlockZ());
        }
        org.domi.furnace.api.world.BlockPos target = p;
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), O, s -> s.setCrystalBeamTarget(target), "EnderCrystal#setBeamTarget");
    }
}

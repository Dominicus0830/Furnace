package org.bukkit.craftbukkit.entity;

/** SHULKER_BULLET 의 감싸개(Paper CraftShulkerBullet 이름·상위). */
public class CraftShulkerBullet extends org.bukkit.craftbukkit.entity.AbstractProjectile implements org.bukkit.entity.ShulkerBullet {

    public CraftShulkerBullet(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftShulkerBullet(server, entity)}. */
    public CraftShulkerBullet(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.projectile.ShulkerBullet entity) { super(server, entity); }

    private static final Class<org.domi.furnace.api.entity.ProjectileState> P = org.domi.furnace.api.entity.ProjectileState.class;

    private static final String[] DIRS = {"DOWN", "UP", "NORTH", "SOUTH", "WEST", "EAST"};

    @Override
    public org.bukkit.entity.Entity getTarget() {
        java.util.UUID id = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::shulkerBulletTarget, null, "ShulkerBullet#getTarget");
        return id == null ? null : org.bukkit.Bukkit.getEntity(id);
    }

    @Override
    public void setTarget(org.bukkit.entity.Entity target) {
        java.util.UUID id = target == null ? null : target.getUniqueId();
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), P, s -> s.setShulkerBulletTarget(id), "ShulkerBullet#setTarget");
    }

    @Override
    public org.bukkit.util.Vector getTargetDelta() {
        double[] d = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::shulkerBulletTargetDelta, new double[3], "ShulkerBullet#getTargetDelta");
        return new org.bukkit.util.Vector(d[0], d[1], d[2]);
    }

    @Override
    public void setTargetDelta(org.bukkit.util.Vector vector) {
        double x = vector.getX(), y = vector.getY(), z = vector.getZ();
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), P, s -> s.setShulkerBulletTargetDelta(x, y, z), "ShulkerBullet#setTargetDelta");
    }

    @Override
    public org.bukkit.block.BlockFace getCurrentMovementDirection() {
        int d = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::shulkerBulletDirection, -1, "ShulkerBullet#getCurrentMovementDirection");
        return d < 0 ? null : org.bukkit.block.BlockFace.valueOf(DIRS[d]);
    }

    @Override
    public void setCurrentMovementDirection(org.bukkit.block.BlockFace face) {
        int d = -1;
        if (face != null) for (int i = 0; i < DIRS.length; i++) if (DIRS[i].equals(face.name())) d = i;
        int dir = d;
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), P, s -> s.setShulkerBulletDirection(dir), "ShulkerBullet#setCurrentMovementDirection");
    }

    @Override public int getFlightSteps() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::shulkerBulletFlightSteps, 0, "ShulkerBullet#getFlightSteps"); }

    @Override public void setFlightSteps(int steps) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), P, s -> s.setShulkerBulletFlightSteps(steps), "ShulkerBullet#setFlightSteps"); }
}

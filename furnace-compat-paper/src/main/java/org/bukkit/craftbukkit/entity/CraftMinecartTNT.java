package org.bukkit.craftbukkit.entity;

/** TNT_MINECART 의 감싸개(Paper CraftMinecartTNT). */
public final class CraftMinecartTNT extends org.bukkit.craftbukkit.entity.CraftMinecart implements org.bukkit.entity.minecart.ExplosiveMinecart {

    public CraftMinecartTNT(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftMinecartTNT(server, entity)}. */
    public CraftMinecartTNT(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.vehicle.MinecartTNT entity) { super(server, entity); }

    private static final Class<org.domi.furnace.api.entity.VehicleState> V = org.domi.furnace.api.entity.VehicleState.class;

    @Override
    public float getYield() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), V, org.domi.furnace.api.entity.VehicleState::minecartYield, 4.0F, "ExplosiveMinecart#getYield"); }

    @Override
    public void setYield(float power) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), V, s -> s.setMinecartYield(power), "ExplosiveMinecart#setYield"); }

    @Override
    public boolean isIncendiary() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), V, org.domi.furnace.api.entity.VehicleState::minecartIncendiary, false, "ExplosiveMinecart#isIncendiary"); }

    @Override
    public void setIsIncendiary(boolean fire) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), V, s -> s.setMinecartIncendiary(fire), "ExplosiveMinecart#setIsIncendiary"); }

    @Override
    public void setFuseTicks(int ticks) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), V, s -> s.setMinecartFuse(ticks), "ExplosiveMinecart#setFuseTicks"); }

    @Override
    public int getFuseTicks() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), V, org.domi.furnace.api.entity.VehicleState::minecartFuse, -1, "ExplosiveMinecart#getFuseTicks"); }

    @Override
    public void ignite() { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), V, org.domi.furnace.api.entity.VehicleState::primeMinecart, "ExplosiveMinecart#ignite"); }

    @Override
    public boolean isIgnited() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), V, org.domi.furnace.api.entity.VehicleState::minecartPrimed, false, "ExplosiveMinecart#isIgnited"); }

    @Override
    public void explode() { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), V, s -> s.explodeMinecart(-1.0), "ExplosiveMinecart#explode"); }

    @Override
    public void explode(double power) {
        com.google.common.base.Preconditions.checkArgument(0 <= power && power <= 5, "Power must be in range [0, 5] (got %s)", power);
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), V, s -> s.explodeMinecart(power), "ExplosiveMinecart#explode");
    }

    @Override
    public float getExplosionSpeedFactor() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), V, org.domi.furnace.api.entity.VehicleState::minecartExplosionSpeedFactor, 1.0F, "ExplosiveMinecart#getExplosionSpeedFactor"); }

    @Override
    public void setExplosionSpeedFactor(float factor) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), V, s -> s.setMinecartExplosionSpeedFactor(factor), "ExplosiveMinecart#setExplosionSpeedFactor"); }
}

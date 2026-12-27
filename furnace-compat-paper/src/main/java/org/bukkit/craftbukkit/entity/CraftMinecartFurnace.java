package org.bukkit.craftbukkit.entity;

/** FURNACE_MINECART 의 감싸개(Paper CraftMinecartFurnace). */
public class CraftMinecartFurnace extends org.bukkit.craftbukkit.entity.CraftMinecart implements org.bukkit.entity.minecart.PoweredMinecart {

    public CraftMinecartFurnace(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftMinecartFurnace(server, entity)}. */
    public CraftMinecartFurnace(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.vehicle.MinecartFurnace entity) { super(server, entity); }

    private static final Class<org.domi.furnace.api.entity.VehicleState> V = org.domi.furnace.api.entity.VehicleState.class;

    @Override
    public int getFuel() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), V, org.domi.furnace.api.entity.VehicleState::minecartFuel, 0, "PoweredMinecart#getFuel"); }

    @Override
    public void setFuel(int fuel) {
        com.google.common.base.Preconditions.checkArgument(fuel >= 0, "ticks cannot be negative");
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), V, s -> s.setMinecartFuel(fuel), "PoweredMinecart#setFuel");
    }

    private double[] push() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), V, org.domi.furnace.api.entity.VehicleState::minecartPush, new double[2], "PoweredMinecart#getPush"); }

    @Override
    public double getPushX() { return push()[0]; }

    @Override
    public double getPushZ() { return push()[1]; }

    @Override
    public void setPushX(double xPush) {
        double z = getPushZ();
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), V, s -> s.setMinecartPush(xPush, z), "PoweredMinecart#setPushX");
    }

    @Override
    public void setPushZ(double zPush) {
        double x = getPushX();
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), V, s -> s.setMinecartPush(x, zPush), "PoweredMinecart#setPushZ");
    }
}

package org.bukkit.craftbukkit.entity;

/** Paper 1.21.1 CraftMinecart 와 같은 자리의 중간 계층(T-264). */
public abstract class CraftMinecart extends org.bukkit.craftbukkit.entity.CraftVehicle implements org.bukkit.entity.Minecart {

    /** Paper CraftMinecart#getHandle. */
    @Override
    public net.minecraft.world.entity.vehicle.AbstractMinecart getHandle() { return (net.minecraft.world.entity.vehicle.AbstractMinecart) super.getHandle(); }

    protected CraftMinecart(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftMinecart(server, entity)}. */
    public CraftMinecart(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.vehicle.AbstractMinecart entity) { super(server, entity); }

    private static final Class<org.domi.furnace.api.entity.VehicleState> V = org.domi.furnace.api.entity.VehicleState.class;

    @Override
    public void setDamage(double damage) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), V, s -> s.setMinecartDamage(damage), "Minecart#setDamage"); }

    @Override
    public double getDamage() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), V, org.domi.furnace.api.entity.VehicleState::minecartDamage, 0.0, "Minecart#getDamage"); }

    @Override
    public double getMaxSpeed() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), V, org.domi.furnace.api.entity.VehicleState::minecartMaxSpeed, 0.4, "Minecart#getMaxSpeed"); }

    @Override
    public void setMaxSpeed(double speed) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), V, s -> s.setMinecartMaxSpeed(speed), "Minecart#setMaxSpeed"); }

    @Override
    public boolean isSlowWhenEmpty() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), V, org.domi.furnace.api.entity.VehicleState::minecartSlowWhenEmpty, true, "Minecart#isSlowWhenEmpty"); }

    @Override
    public void setSlowWhenEmpty(boolean slow) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), V, s -> s.setMinecartSlowWhenEmpty(slow), "Minecart#setSlowWhenEmpty"); }

    @Override
    public net.kyori.adventure.util.TriState getFrictionState() { return net.kyori.adventure.util.TriState.values()[org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), V, org.domi.furnace.api.entity.VehicleState::minecartFrictionState, 0, "Minecart#getFrictionState")]; }

    @Override
    public void setFrictionState(net.kyori.adventure.util.TriState state) {
        java.util.Objects.requireNonNull(state, "state may not be null");
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), V, s -> s.setMinecartFrictionState(state.ordinal()), "Minecart#setFrictionState");
    }

    private static org.bukkit.util.Vector vec(double[] a) { return new org.bukkit.util.Vector(a[0], a[1], a[2]); }

    @Override
    public org.bukkit.util.Vector getFlyingVelocityMod() { return vec(org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), V, org.domi.furnace.api.entity.VehicleState::minecartFlyingMod, new double[] {0.95, 0.95, 0.95}, "Minecart#getFlyingVelocityMod")); }

    @Override
    public void setFlyingVelocityMod(org.bukkit.util.Vector flying) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), V, s -> s.setMinecartFlyingMod(flying.getX(), flying.getY(), flying.getZ()), "Minecart#setFlyingVelocityMod"); }

    @Override
    public org.bukkit.util.Vector getDerailedVelocityMod() { return vec(org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), V, org.domi.furnace.api.entity.VehicleState::minecartDerailedMod, new double[] {0.5, 0.5, 0.5}, "Minecart#getDerailedVelocityMod")); }

    @Override
    public void setDerailedVelocityMod(org.bukkit.util.Vector derailed) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), V, s -> s.setMinecartDerailedMod(derailed.getX(), derailed.getY(), derailed.getZ()), "Minecart#setDerailedVelocityMod"); }

    @Override
    public void setDisplayBlock(org.bukkit.material.MaterialData material) {
        org.bukkit.block.data.BlockData data = material == null ? null : material.getItemType().createBlockData();
        setDisplayBlockData(data);
    }

    @Override
    public org.bukkit.material.MaterialData getDisplayBlock() {
        return new org.bukkit.material.MaterialData(getDisplayBlockData().getMaterial());
    }

    @Override
    public void setDisplayBlockData(org.bukkit.block.data.BlockData blockData) {
        org.domi.furnace.api.world.BlockData d = blockData == null ? null : ((org.bukkit.craftbukkit.block.data.CraftBlockData) blockData).furnace();
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), V, s -> s.setMinecartDisplayBlock(d), "Minecart#setDisplayBlockData");
    }

    @Override
    public org.bukkit.block.data.BlockData getDisplayBlockData() {
        org.domi.furnace.api.world.BlockData d = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), V, org.domi.furnace.api.entity.VehicleState::minecartDisplayBlock, null, "Minecart#getDisplayBlockData");
        return org.domi.furnace.compat.paper.CompatBlockData.of(d);
    }

    @Override
    public void setDisplayBlockOffset(int offset) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), V, s -> s.setMinecartDisplayOffset(offset), "Minecart#setDisplayBlockOffset"); }

    @Override
    public int getDisplayBlockOffset() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), V, org.domi.furnace.api.entity.VehicleState::minecartDisplayOffset, 6, "Minecart#getDisplayBlockOffset"); }

    @Override
    public org.bukkit.Material getMinecartMaterial() {
        return org.bukkit.Material.matchMaterial(org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), V, org.domi.furnace.api.entity.VehicleState::minecartItem, "minecraft:minecart", "Minecart#getMinecartMaterial"));
    }
}

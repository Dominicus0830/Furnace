package org.bukkit.craftbukkit.entity;

/** BOAT 의 감싸개(Paper CraftBoat 이름·상위). */
public class CraftBoat extends org.bukkit.craftbukkit.entity.CraftVehicle implements org.bukkit.entity.Boat, io.papermc.paper.entity.PaperLeashable {

    /** Paper CraftBoat#getHandle. */
    @Override
    public net.minecraft.world.entity.vehicle.Boat getHandle() { return (net.minecraft.world.entity.vehicle.Boat) super.getHandle(); }

    public CraftBoat(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    private static final Class<org.domi.furnace.api.entity.VehicleState> V = org.domi.furnace.api.entity.VehicleState.class;

    private static org.bukkit.entity.Boat.Type typeOf(int ordinal) {
        var all = org.bukkit.entity.Boat.Type.values();
        return ordinal >= 0 && ordinal < all.length ? all[ordinal] : org.bukkit.entity.Boat.Type.OAK;
    }

    /** Paper getTreeSpecies: 가문비·자작·정글·아카시아·짙은 참나무만 따로, 나머지는 GENERIC. */
    private static org.bukkit.TreeSpecies speciesOf(org.bukkit.entity.Boat.Type type) {
        return switch (type) {
            case SPRUCE -> org.bukkit.TreeSpecies.REDWOOD;
            case BIRCH -> org.bukkit.TreeSpecies.BIRCH;
            case JUNGLE -> org.bukkit.TreeSpecies.JUNGLE;
            case ACACIA -> org.bukkit.TreeSpecies.ACACIA;
            case DARK_OAK -> org.bukkit.TreeSpecies.DARK_OAK;
            default -> org.bukkit.TreeSpecies.GENERIC;
        };
    }

    private static org.bukkit.entity.Boat.Type typeOf(org.bukkit.TreeSpecies species) {
        return switch (species) {
            case REDWOOD -> org.bukkit.entity.Boat.Type.SPRUCE;
            case BIRCH -> org.bukkit.entity.Boat.Type.BIRCH;
            case JUNGLE -> org.bukkit.entity.Boat.Type.JUNGLE;
            case ACACIA -> org.bukkit.entity.Boat.Type.ACACIA;
            case DARK_OAK -> org.bukkit.entity.Boat.Type.DARK_OAK;
            default -> org.bukkit.entity.Boat.Type.OAK;
        };
    }

    @Override
    public org.bukkit.TreeSpecies getWoodType() { return speciesOf(getBoatType()); }

    @Override
    public void setWoodType(org.bukkit.TreeSpecies species) { setBoatType(typeOf(species)); }

    @Override
    public org.bukkit.entity.Boat.Type getBoatType() { return typeOf(org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), V, org.domi.furnace.api.entity.VehicleState::boatType, 0, "Boat#getBoatType")); }

    @Override
    public void setBoatType(org.bukkit.entity.Boat.Type type) {
        if (type == null) throw new IllegalArgumentException("Boat.Type cannot be null");
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), V, s -> s.setBoatType(type.ordinal()), "Boat#setBoatType");
    }

    @Override
    public org.bukkit.Material getBoatMaterial() {
        String key = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), V, org.domi.furnace.api.entity.VehicleState::boatDropItem, "minecraft:oak_boat", "Boat#getBoatMaterial");
        return org.bukkit.Material.matchMaterial(key);
    }

    @Override
    public org.bukkit.entity.Boat.Status getStatus() {
        int o = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), V, org.domi.furnace.api.entity.VehicleState::boatStatus, 0, "Boat#getStatus");
        return org.bukkit.entity.Boat.Status.values()[o];
    }

    @Override
    public double getMaxSpeed() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), V, org.domi.furnace.api.entity.VehicleState::boatMaxSpeed, 0.4, "Boat#getMaxSpeed"); }

    @Override
    public void setMaxSpeed(double speed) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), V, s -> s.setBoatMaxSpeed(speed), "Boat#setMaxSpeed"); }

    @Override
    public double getOccupiedDeceleration() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), V, org.domi.furnace.api.entity.VehicleState::boatOccupiedDeceleration, 0.2, "Boat#getOccupiedDeceleration"); }

    @Override
    public void setOccupiedDeceleration(double rate) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), V, s -> s.setBoatOccupiedDeceleration(rate), "Boat#setOccupiedDeceleration"); }

    @Override
    public double getUnoccupiedDeceleration() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), V, org.domi.furnace.api.entity.VehicleState::boatUnoccupiedDeceleration, -1.0, "Boat#getUnoccupiedDeceleration"); }

    @Override
    public void setUnoccupiedDeceleration(double rate) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), V, s -> s.setBoatUnoccupiedDeceleration(rate), "Boat#setUnoccupiedDeceleration"); }

    @Override
    public boolean getWorkOnLand() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), V, org.domi.furnace.api.entity.VehicleState::boatWorkOnLand, false, "Boat#getWorkOnLand"); }

    @Override
    public void setWorkOnLand(boolean workOnLand) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), V, s -> s.setBoatWorkOnLand(workOnLand), "Boat#setWorkOnLand"); }
}

package org.bukkit.craftbukkit.entity;

/** 배·뗏목 감싸개의 바탕(Paper CraftBoat). 나무 종류는 엔티티 종류로 정해지며 종류별 하위 클래스가 org.bukkit.craftbukkit.entity.boat 에 있다. */
public abstract class CraftBoat extends org.bukkit.craftbukkit.entity.CraftVehicle implements org.bukkit.entity.Boat, io.papermc.paper.entity.PaperLeashable {

    /** Paper CraftBoat#getHandle. */
    @Override
    public net.minecraft.world.entity.vehicle.AbstractBoat getHandle() { return (net.minecraft.world.entity.vehicle.AbstractBoat) super.getHandle(); }

    protected CraftBoat(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftBoat(server, entity)}. */
    public CraftBoat(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.vehicle.AbstractBoat entity) { super(server, entity); }

    private static final Class<org.domi.furnace.api.entity.VehicleState> V = org.domi.furnace.api.entity.VehicleState.class;

    /** 엔티티 종류 키의 나무 부분("oak"·"dark_oak"·"bamboo" …). */
    private String wood() {
        String key = furnaceHandle().type().substring("minecraft:".length());
        return key.endsWith("_raft") ? "bamboo" : key.substring(0, key.length() - (key.endsWith("_chest_boat") ? "_chest_boat" : "_boat").length());
    }

    /** Paper getTreeSpecies: 가문비·자작·정글·아카시아·짙은 참나무만 따로, 나머지(창백한 참나무 포함)는 GENERIC. */
    @Override
    public org.bukkit.TreeSpecies getWoodType() {
        return switch (wood()) {
            case "spruce" -> org.bukkit.TreeSpecies.REDWOOD;
            case "birch" -> org.bukkit.TreeSpecies.BIRCH;
            case "jungle" -> org.bukkit.TreeSpecies.JUNGLE;
            case "acacia" -> org.bukkit.TreeSpecies.ACACIA;
            case "dark_oak" -> org.bukkit.TreeSpecies.DARK_OAK;
            default -> org.bukkit.TreeSpecies.GENERIC;
        };
    }

    @Override
    public void setWoodType(org.bukkit.TreeSpecies species) { throw new UnsupportedOperationException("Not supported - you must spawn a new entity to change boat type."); }

    /** Paper 1.21.3 의 Boat.Type 에는 창백한 참나무가 없어 Paper 처럼 예외가 난다. */
    @Override
    public org.bukkit.entity.Boat.Type getBoatType() {
        String name = wood().toUpperCase(java.util.Locale.ROOT);
        for (var t : org.bukkit.entity.Boat.Type.values()) if (t.name().equals(name)) return t;
        throw new EnumConstantNotPresentException(org.bukkit.entity.Boat.Type.class, name);
    }

    @Override
    public void setBoatType(org.bukkit.entity.Boat.Type type) { throw new UnsupportedOperationException("Not supported - you must spawn a new entity to change boat type."); }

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

package org.bukkit.craftbukkit.entity;

import org.domi.furnace.compat.paper.EntityStates;

import org.domi.furnace.api.entity.MobState;

/** TURTLE 의 감싸개(Paper CraftTurtle 이름·상위). */
public class CraftTurtle extends org.bukkit.craftbukkit.entity.CraftAnimals implements org.bukkit.entity.Turtle {

    public CraftTurtle(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftTurtle(server, entity)}. */
    public CraftTurtle(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.Turtle entity) { super(server, entity); }

    private static final Class<MobState> M = MobState.class;

    private org.bukkit.Location at(org.domi.furnace.api.world.BlockPos p) { return p == null ? null : new org.bukkit.Location(getWorld(), p.x(), p.y(), p.z()); }

    private static org.domi.furnace.api.world.BlockPos pos(org.bukkit.Location l) { return new org.domi.furnace.api.world.BlockPos(l.getBlockX(), l.getBlockY(), l.getBlockZ()); }

    @Override public org.bukkit.Location getHome() { return at(EntityStates.read(furnaceHandle(), M, MobState::turtleHome, null, "Turtle#getHome")); }

    @Override
    public void setHome(org.bukkit.Location location) {
        org.domi.furnace.api.world.BlockPos p = pos(location);
        EntityStates.write(furnaceHandle(), M, s -> s.setTurtleHome(p), "Turtle#setHome");
    }

    @Override public boolean hasEgg() { return EntityStates.read(furnaceHandle(), M, MobState::turtleHasEgg, false, "Turtle#hasEgg"); }

    @Override public void setHasEgg(boolean hasEgg) { EntityStates.write(furnaceHandle(), M, s -> s.setTurtleHasEgg(hasEgg), "Turtle#setHasEgg"); }

    @Override public boolean isLayingEgg() { return EntityStates.read(furnaceHandle(), M, MobState::turtleLayingEgg, false, "Turtle#isLayingEgg"); }

    @Override public boolean isGoingHome() { return EntityStates.read(furnaceHandle(), M, MobState::turtleGoingHome, false, "Turtle#isGoingHome"); }

    @Override public boolean isDigging() { return isLayingEgg(); }
}

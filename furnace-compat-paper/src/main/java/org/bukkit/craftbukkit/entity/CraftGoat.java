package org.bukkit.craftbukkit.entity;

import org.domi.furnace.compat.paper.EntityStates;

import org.domi.furnace.api.entity.MobState;

/** GOAT 의 감싸개(Paper CraftGoat 이름·상위). */
public class CraftGoat extends org.bukkit.craftbukkit.entity.CraftAnimals implements org.bukkit.entity.Goat {

    public CraftGoat(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftGoat(server, entity)}. */
    public CraftGoat(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.goat.Goat entity) { super(server, entity); }

    private static final Class<MobState> M = MobState.class;

    @Override public boolean hasLeftHorn() { return EntityStates.read(furnaceHandle(), M, MobState::goatLeftHorn, true, "Goat#hasLeftHorn"); }

    @Override public void setLeftHorn(boolean hasHorn) { EntityStates.write(furnaceHandle(), M, s -> s.setGoatLeftHorn(hasHorn), "Goat#setLeftHorn"); }

    @Override public boolean hasRightHorn() { return EntityStates.read(furnaceHandle(), M, MobState::goatRightHorn, true, "Goat#hasRightHorn"); }

    @Override public void setRightHorn(boolean hasHorn) { EntityStates.write(furnaceHandle(), M, s -> s.setGoatRightHorn(hasHorn), "Goat#setRightHorn"); }

    @Override public boolean isScreaming() { return EntityStates.read(furnaceHandle(), M, MobState::goatScreaming, false, "Goat#isScreaming"); }

    @Override public void setScreaming(boolean screaming) { EntityStates.write(furnaceHandle(), M, s -> s.setGoatScreaming(screaming), "Goat#setScreaming"); }

    @Override
    public void ram(org.bukkit.entity.LivingEntity entity) {
        org.bukkit.Location at = entity.getLocation();
        EntityStates.write(furnaceHandle(), M, s -> s.goatRam(at.getX(), at.getY(), at.getZ()), "Goat#ram");
    }
}

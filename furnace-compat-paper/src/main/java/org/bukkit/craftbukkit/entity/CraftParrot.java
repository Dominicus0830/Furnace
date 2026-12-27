package org.bukkit.craftbukkit.entity;

import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** PARROT 의 감싸개(Paper CraftParrot 이름·상위). */
public class CraftParrot extends org.bukkit.craftbukkit.entity.CraftTameableAnimal implements org.bukkit.entity.Parrot {

    public CraftParrot(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftParrot(server, entity)}. */
    public CraftParrot(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.Parrot entity) { super(server, entity); }

    @Override public boolean isDancing() { return EntityStates.read(furnaceHandle(), MobState.class, MobState::parrotDancing, false, "Parrot#isDancing"); }

    @Override public Variant getVariant() { return Variant.values()[EntityStates.read(furnaceHandle(), MobState.class, MobState::parrotVariant, 0, "Parrot#getVariant")]; }

    @Override
    public void setVariant(Variant variant) {
        if (variant == null) throw new IllegalArgumentException("variant");
        EntityStates.write(furnaceHandle(), MobState.class, s -> s.setParrotVariant(variant.ordinal()), "Parrot#setVariant");
    }
}

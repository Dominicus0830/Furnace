package org.bukkit.craftbukkit.entity;

import com.google.common.base.Preconditions;
import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

public class CraftWolf extends org.bukkit.craftbukkit.entity.CraftTameableAnimal implements org.bukkit.entity.Wolf {

    private static final Class<MobState> M = MobState.class;

    public CraftWolf(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftWolf(server, entity)}. */
    public CraftWolf(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.Wolf entity) { super(server, entity); }

    @Override
    public boolean isAngry() { return EntityStates.read(furnaceHandle(), M, MobState::angerTime, 0, "Wolf#isAngry") > 0; }

    @Override
    public void setAngry(boolean angry) { EntityStates.write(furnaceHandle(), M, s -> s.setAngry(angry), "Wolf#setAngry"); }

    @Override
    public org.bukkit.DyeColor getCollarColor() {
        return org.bukkit.DyeColor.getByWoolData((byte) (int) EntityStates.read(furnaceHandle(), M, MobState::collarColor, 14, "Wolf#getCollarColor"));
    }

    @Override
    public void setCollarColor(org.bukkit.DyeColor color) {
        int id = color.getWoolData();
        EntityStates.write(furnaceHandle(), M, s -> s.setCollarColor(id), "Wolf#setCollarColor");
    }

    @Override
    public boolean isWet() { return EntityStates.read(furnaceHandle(), M, MobState::wolfWet, false, "Wolf#isWet"); }

    @Override
    public float getTailAngle() { return EntityStates.read(furnaceHandle(), M, MobState::wolfTailAngle, (float) Math.PI / 5F, "Wolf#getTailAngle"); }

    @Override
    public boolean isInterested() { return EntityStates.read(furnaceHandle(), M, MobState::wolfInterested, false, "Wolf#isInterested"); }

    @Override
    public void setInterested(boolean interested) { EntityStates.write(furnaceHandle(), M, s -> s.setWolfInterested(interested), "Wolf#setInterested"); }
}

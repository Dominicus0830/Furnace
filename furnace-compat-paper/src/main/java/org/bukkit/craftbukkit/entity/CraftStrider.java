package org.bukkit.craftbukkit.entity;

import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** STRIDER 의 감싸개(Paper CraftStrider 이름·상위). */
public class CraftStrider extends org.bukkit.craftbukkit.entity.CraftAnimals implements org.bukkit.entity.Strider {

    public CraftStrider(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftStrider(server, entity)}. */
    public CraftStrider(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.Strider entity) { super(server, entity); }

    @Override public boolean isShivering() { return EntityStates.read(furnaceHandle(), MobState.class, MobState::striderShivering, false, "Strider#isShivering"); }

    @Override public void setShivering(boolean shivering) { EntityStates.write(furnaceHandle(), MobState.class, s -> s.setStriderShivering(shivering), "Strider#setShivering"); }

    private static final Class<org.domi.furnace.api.entity.MobState> M = org.domi.furnace.api.entity.MobState.class;

    @Override
    public boolean hasSaddle() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::steerSaddle, false, "Strider#hasSaddle"); }

    @Override
    public void setSaddle(boolean saddled) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setSteerSaddle(saddled), "Strider#setSaddle"); }

    @Override
    public int getBoostTicks() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::steerBoostTicks, 0, "Strider#getBoostTicks"); }

    @Override
    public void setBoostTicks(int ticks) {
        com.google.common.base.Preconditions.checkArgument(ticks >= 0, "ticks must be >= 0");
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setSteerBoostTicks(ticks), "Strider#setBoostTicks");
    }

    @Override
    public int getCurrentBoostTicks() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::steerCurrentBoostTicks, 0, "Strider#getCurrentBoostTicks"); }

    @Override
    public void setCurrentBoostTicks(int ticks) {
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setSteerCurrentBoostTicks(ticks), "Strider#setCurrentBoostTicks");
    }

    @Override
    public org.bukkit.Material getSteerMaterial() { return org.bukkit.Material.WARPED_FUNGUS_ON_A_STICK; }
}

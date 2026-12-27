package org.bukkit.craftbukkit.entity;

import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** CHICKEN 의 감싸개(Paper CraftChicken 이름·상위). */
public class CraftChicken extends org.bukkit.craftbukkit.entity.CraftAnimals implements org.bukkit.entity.Chicken {

    public CraftChicken(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftChicken(server, entity)}. */
    public CraftChicken(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.Chicken entity) { super(server, entity); }

    @Override public int getEggLayTime() { return EntityStates.read(furnaceHandle(), MobState.class, MobState::chickenEggLayTime, 0, "Chicken#getEggLayTime"); }

    @Override public void setEggLayTime(int eggLayTime) { EntityStates.write(furnaceHandle(), MobState.class, s -> s.setChickenEggLayTime(eggLayTime), "Chicken#setEggLayTime"); }

    @Override public boolean isChickenJockey() { return EntityStates.read(furnaceHandle(), MobState.class, MobState::chickenJockey, false, "Chicken#isChickenJockey"); }

    @Override public void setIsChickenJockey(boolean isChickenJockey) { EntityStates.write(furnaceHandle(), MobState.class, s -> s.setChickenJockey(isChickenJockey), "Chicken#setIsChickenJockey"); }
}

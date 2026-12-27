package org.bukkit.craftbukkit.entity;

/** Paper 1.21.1 CraftChestedHorse 와 같은 자리의 중간 계층(T-264). */
public abstract class CraftChestedHorse extends org.bukkit.craftbukkit.entity.CraftAbstractHorse implements org.bukkit.entity.ChestedHorse {

    protected CraftChestedHorse(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftChestedHorse(server, entity)}. */
    public CraftChestedHorse(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.horse.AbstractChestedHorse entity) { super(server, entity); }

    private static final Class<org.domi.furnace.api.entity.MobState> M = org.domi.furnace.api.entity.MobState.class;

    @Override public boolean isCarryingChest() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::chestedHorseChest, false, "ChestedHorse#isCarryingChest"); }

    @Override public void setCarryingChest(boolean carryingChest) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setChestedHorseChest(carryingChest), "ChestedHorse#setCarryingChest"); }
}

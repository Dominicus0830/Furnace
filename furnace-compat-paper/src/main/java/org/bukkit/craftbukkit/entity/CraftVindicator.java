package org.bukkit.craftbukkit.entity;

import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** VINDICATOR 의 감싸개(Paper CraftVindicator 이름·상위). */
public class CraftVindicator extends org.bukkit.craftbukkit.entity.CraftIllager implements org.bukkit.entity.Vindicator {

    public CraftVindicator(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftVindicator(server, entity)}. */
    public CraftVindicator(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.Vindicator entity) { super(server, entity); }

    @Override public boolean isJohnny() { return EntityStates.read(furnaceHandle(), MobState.class, MobState::vindicatorJohnny, false, "Vindicator#isJohnny"); }

    @Override public void setJohnny(boolean johnny) { EntityStates.write(furnaceHandle(), MobState.class, s -> s.setVindicatorJohnny(johnny), "Vindicator#setJohnny"); }
}

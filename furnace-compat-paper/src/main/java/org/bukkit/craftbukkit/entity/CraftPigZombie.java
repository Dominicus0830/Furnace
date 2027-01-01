package org.bukkit.craftbukkit.entity;

import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** ZOMBIFIED_PIGLIN 의 감싸개(Paper CraftPigZombie 이름·상위). */
public class CraftPigZombie extends org.bukkit.craftbukkit.entity.CraftZombie implements org.bukkit.entity.PigZombie {

    public CraftPigZombie(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftPigZombie(server, entity)}. */
    public CraftPigZombie(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.ZombifiedPiglin entity) { super(server, entity); }

    @Override public int getAnger() { return EntityStates.read(furnaceHandle(), MobState.class, MobState::angerTime, 0, "PigZombie#getAnger"); }

    @Override public void setAnger(int level) { EntityStates.write(furnaceHandle(), MobState.class, s -> s.setAngerTime(level), "PigZombie#setAnger"); }

    @Override public void setAngry(boolean angry) { setAnger(angry ? 400 : 0); }

    @Override public boolean isAngry() { return getAnger() > 0; }

    @Override public boolean isConverting() { return false; }

    @Override public int getConversionTime() { throw new UnsupportedOperationException("Not supported by this Entity."); }

    @Override public void setConversionTime(int time) { throw new UnsupportedOperationException("Not supported by this Entity."); }
}

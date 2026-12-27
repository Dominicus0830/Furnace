package org.bukkit.craftbukkit.entity;

import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** SNOW_GOLEM 의 감싸개(Paper CraftSnowman 이름·상위). */
public class CraftSnowman extends org.bukkit.craftbukkit.entity.CraftGolem implements org.bukkit.entity.Snowman, io.papermc.paper.entity.PaperShearable, com.destroystokyo.paper.entity.CraftRangedEntity {

    public CraftSnowman(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftSnowman(server, entity)}. */
    public CraftSnowman(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.SnowGolem entity) { super(server, entity); }

    @Override public boolean isDerp() { return EntityStates.read(furnaceHandle(), MobState.class, MobState::snowGolemDerp, false, "Snowman#isDerp"); }

    @Override public void setDerp(boolean derpMode) { EntityStates.write(furnaceHandle(), MobState.class, s -> s.setSnowGolemDerp(derpMode), "Snowman#setDerp"); }
}

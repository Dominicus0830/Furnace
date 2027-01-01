package org.bukkit.craftbukkit.entity;

import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** GLOW_SQUID 의 감싸개(Paper CraftGlowSquid 이름·상위). */
public class CraftGlowSquid extends org.bukkit.craftbukkit.entity.CraftSquid implements org.bukkit.entity.GlowSquid {

    public CraftGlowSquid(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftGlowSquid(server, entity)}. */
    public CraftGlowSquid(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.GlowSquid entity) { super(server, entity); }

    @Override public int getDarkTicksRemaining() { return EntityStates.read(furnaceHandle(), MobState.class, MobState::glowSquidDarkTicks, 0, "GlowSquid#getDarkTicksRemaining"); }

    @Override
    public void setDarkTicksRemaining(int darkTicksRemaining) {
        if (darkTicksRemaining < 0) throw new IllegalArgumentException("darkTicksRemaining must be >= 0");
        EntityStates.write(furnaceHandle(), MobState.class, s -> s.setGlowSquidDarkTicks(darkTicksRemaining), "GlowSquid#setDarkTicksRemaining");
    }
}

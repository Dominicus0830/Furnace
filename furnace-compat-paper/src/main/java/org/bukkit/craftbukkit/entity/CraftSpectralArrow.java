package org.bukkit.craftbukkit.entity;

/** SPECTRAL_ARROW 의 감싸개(Paper CraftSpectralArrow 이름·상위). */
public class CraftSpectralArrow extends org.bukkit.craftbukkit.entity.CraftAbstractArrow implements org.bukkit.entity.SpectralArrow {

    private static final Class<org.domi.furnace.api.entity.ProjectileState> P = org.domi.furnace.api.entity.ProjectileState.class;

    public CraftSpectralArrow(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftSpectralArrow(server, entity)}. */
    public CraftSpectralArrow(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.projectile.SpectralArrow entity) { super(server, entity); }

    @Override public int getGlowingTicks() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::spectralArrowGlowingTicks, 200, "SpectralArrow#getGlowingTicks"); }

    @Override public void setGlowingTicks(int duration) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), P, s -> s.setSpectralArrowGlowingTicks(duration), "SpectralArrow#setGlowingTicks"); }
}

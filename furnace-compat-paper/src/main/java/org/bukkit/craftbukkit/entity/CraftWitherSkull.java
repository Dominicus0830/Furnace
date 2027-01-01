package org.bukkit.craftbukkit.entity;

/** WITHER_SKULL 의 감싸개(Paper CraftWitherSkull 이름·상위). */
public class CraftWitherSkull extends org.bukkit.craftbukkit.entity.CraftFireball implements org.bukkit.entity.WitherSkull {

    private static final Class<org.domi.furnace.api.entity.ProjectileState> P = org.domi.furnace.api.entity.ProjectileState.class;

    public CraftWitherSkull(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftWitherSkull(server, entity)}. */
    public CraftWitherSkull(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.projectile.WitherSkull entity) { super(server, entity); }

    @Override public boolean isCharged() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::witherSkullCharged, false, "WitherSkull#isCharged"); }

    @Override public void setCharged(boolean charged) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), P, s -> s.setWitherSkullCharged(charged), "WitherSkull#setCharged"); }
}

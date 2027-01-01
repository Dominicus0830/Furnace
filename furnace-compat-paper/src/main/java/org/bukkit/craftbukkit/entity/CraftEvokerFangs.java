package org.bukkit.craftbukkit.entity;

/** EVOKER_FANGS 의 감싸개(Paper CraftEvokerFangs 이름·상위). */
public class CraftEvokerFangs extends org.bukkit.craftbukkit.entity.CraftEntity implements org.bukkit.entity.EvokerFangs {

    private static final Class<org.domi.furnace.api.entity.EvokerFangsState> S = org.domi.furnace.api.entity.EvokerFangsState.class;

    public CraftEvokerFangs(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftEvokerFangs(server, entity)}. */
    public CraftEvokerFangs(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.projectile.EvokerFangs entity) { super(server, entity); }

    @Override public int getAttackDelay() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), S, org.domi.furnace.api.entity.EvokerFangsState::attackDelay, 0, "EvokerFangs#getAttackDelay"); }

    @Override
    public void setAttackDelay(int delay) {
        com.google.common.base.Preconditions.checkArgument(delay >= 0, "Delay must be positive");
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), S, s -> s.setAttackDelay(delay), "EvokerFangs#setAttackDelay");
    }

    @Override
    public org.bukkit.entity.LivingEntity getOwner() {
        java.util.UUID id = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), S, org.domi.furnace.api.entity.EvokerFangsState::ownerUuid, null, "EvokerFangs#getOwner");
        return id == null ? null : (org.bukkit.entity.LivingEntity) org.bukkit.Bukkit.getEntity(id);
    }

    @Override
    public void setOwner(org.bukkit.entity.LivingEntity owner) {
        java.util.UUID id = owner == null ? null : owner.getUniqueId();
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), S, s -> s.setOwnerUuid(id), "EvokerFangs#setOwner");
    }
}

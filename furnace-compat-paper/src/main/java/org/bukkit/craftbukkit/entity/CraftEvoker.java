package org.bukkit.craftbukkit.entity;

/** EVOKER 의 감싸개(Paper CraftEvoker 이름·상위). */
public class CraftEvoker extends org.bukkit.craftbukkit.entity.CraftSpellcaster implements org.bukkit.entity.Evoker {

    private static final Class<org.domi.furnace.api.entity.MobState> M = org.domi.furnace.api.entity.MobState.class;

    public CraftEvoker(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftEvoker(server, entity)}. */
    public CraftEvoker(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.Evoker entity) { super(server, entity); }

    @Override
    public org.bukkit.entity.Evoker.Spell getCurrentSpell() {
        return org.bukkit.entity.Evoker.Spell.values()[org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::spellcasterSpell, 0, "Evoker#getCurrentSpell")];
    }

    @Override
    public void setCurrentSpell(org.bukkit.entity.Evoker.Spell spell) {
        int ordinal = spell == null ? 0 : spell.ordinal();
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setSpellcasterSpell(ordinal), "Evoker#setCurrentSpell");
    }

    @Override
    public org.bukkit.entity.Sheep getWololoTarget() {
        java.util.UUID id = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::evokerWololoTarget, null, "Evoker#getWololoTarget");
        return id == null ? null : (org.bukkit.entity.Sheep) org.bukkit.Bukkit.getEntity(id);
    }

    @Override
    public void setWololoTarget(org.bukkit.entity.Sheep sheep) {
        java.util.UUID id = sheep == null ? null : sheep.getUniqueId();
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setEvokerWololoTarget(id), "Evoker#setWololoTarget");
    }
}

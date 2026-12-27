package org.bukkit.craftbukkit.entity;

/** Paper 1.21.1 CraftSpellcaster 와 같은 자리의 중간 계층(T-264). */
public class CraftSpellcaster extends org.bukkit.craftbukkit.entity.CraftIllager implements org.bukkit.entity.Spellcaster {

    private static final Class<org.domi.furnace.api.entity.MobState> M = org.domi.furnace.api.entity.MobState.class;

    public CraftSpellcaster(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftSpellcaster(server, entity)}. */
    public CraftSpellcaster(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.SpellcasterIllager entity) { super(server, entity); }

    @Override
    public org.bukkit.entity.Spellcaster.Spell getSpell() {
        return org.bukkit.entity.Spellcaster.Spell.values()[org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::spellcasterSpell, 0, "Spellcaster#getSpell")];
    }

    @Override
    public void setSpell(org.bukkit.entity.Spellcaster.Spell spell) {
        com.google.common.base.Preconditions.checkArgument(spell != null, "Use Spell.NONE");
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setSpellcasterSpell(spell.ordinal()), "Spellcaster#setSpell");
    }
}

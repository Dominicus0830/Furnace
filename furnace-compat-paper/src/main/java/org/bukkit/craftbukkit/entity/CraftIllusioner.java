package org.bukkit.craftbukkit.entity;

/** ILLUSIONER 의 감싸개(Paper CraftIllusioner 이름·상위). */
public class CraftIllusioner extends org.bukkit.craftbukkit.entity.CraftSpellcaster implements org.bukkit.entity.Illusioner, com.destroystokyo.paper.entity.CraftRangedEntity {

    public CraftIllusioner(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftIllusioner(server, entity)}. */
    public CraftIllusioner(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.Illusioner entity) { super(server, entity); }
}

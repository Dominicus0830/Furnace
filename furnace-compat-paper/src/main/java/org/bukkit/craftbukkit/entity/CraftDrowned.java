package org.bukkit.craftbukkit.entity;

/** DROWNED 의 감싸개(Paper CraftDrowned 이름·상위). */
public class CraftDrowned extends org.bukkit.craftbukkit.entity.CraftZombie implements org.bukkit.entity.Drowned, com.destroystokyo.paper.entity.CraftRangedEntity {

    public CraftDrowned(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftDrowned(server, entity)}. */
    public CraftDrowned(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.Drowned entity) { super(server, entity); }
}

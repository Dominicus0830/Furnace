package org.bukkit.craftbukkit.entity;

/** 행복한 가스트의 감싸개(Paper CraftHappyGhast). */
public class CraftHappyGhast extends CraftAnimals implements org.bukkit.entity.HappyGhast {

    public CraftHappyGhast(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftHappyGhast(server, entity)}. */
    public CraftHappyGhast(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.HappyGhast entity) { super(server, entity); }
}

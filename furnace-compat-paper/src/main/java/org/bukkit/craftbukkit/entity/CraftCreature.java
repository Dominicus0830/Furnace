package org.bukkit.craftbukkit.entity;

/** 생물(CraftBukkit 계층 칸). */
public abstract class CraftCreature extends CraftMob implements org.bukkit.entity.Creature {

    /** Paper CraftCreature#getHandle. */
    @Override
    public net.minecraft.world.entity.PathfinderMob getHandle() { return (net.minecraft.world.entity.PathfinderMob) super.getHandle(); }

    /** 하위 종류가 부른다. */
    protected CraftCreature(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftCreature(server, entity)}. */
    public CraftCreature(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.PathfinderMob entity) { super(server, entity); }
}

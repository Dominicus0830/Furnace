package org.bukkit.craftbukkit.entity;

/** 소와 버섯소의 공통 상위(Paper CraftAbstractCow, 1.21.5). */
public abstract class CraftAbstractCow extends CraftAnimals implements org.bukkit.entity.AbstractCow {

    public CraftAbstractCow(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftAbstractCow(server, entity)}. */
    public CraftAbstractCow(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.AbstractCow entity) { super(server, entity); }
}

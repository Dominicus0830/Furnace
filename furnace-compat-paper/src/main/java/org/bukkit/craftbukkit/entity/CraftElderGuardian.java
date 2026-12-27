package org.bukkit.craftbukkit.entity;

/** ELDER_GUARDIAN 의 감싸개(Paper CraftElderGuardian 이름·상위). */
public class CraftElderGuardian extends org.bukkit.craftbukkit.entity.CraftGuardian implements org.bukkit.entity.ElderGuardian {

    public CraftElderGuardian(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftElderGuardian(server, entity)}. */
    public CraftElderGuardian(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.ElderGuardian entity) { super(server, entity); }

    @Override public boolean isElder() { return true; }
}

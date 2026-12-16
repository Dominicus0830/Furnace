package org.bukkit.craftbukkit.entity;

/** ELDER_GUARDIAN 의 감싸개(Paper CraftElderGuardian 이름·상위). */
public class CraftElderGuardian extends org.bukkit.craftbukkit.entity.CraftGuardian implements org.bukkit.entity.ElderGuardian {

    public CraftElderGuardian(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    @Override public boolean isElder() { return true; }
}

package org.bukkit.craftbukkit.entity;

/** LEASH_KNOT 의 감싸개(Paper CraftLeash 이름·상위). Hanging 멤버는 걸이 상태를 따른다. */
public class CraftLeash extends org.bukkit.craftbukkit.entity.CraftHanging implements org.bukkit.entity.LeashHitch {

    public CraftLeash(org.domi.furnace.api.entity.Entity handle) { super(handle); }
}

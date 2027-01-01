// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** GIANT 의 감싸개(Paper CraftGiant 이름·상위). */
public class CraftGiant extends org.bukkit.craftbukkit.entity.CraftMonster implements org.bukkit.entity.Giant {

    public CraftGiant(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftGiant(server, entity)}. */
    public CraftGiant(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.Giant entity) { super(server, entity); }
}

// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** BLAZE 의 감싸개(Paper CraftBlaze 이름·상위). */
public class CraftBlaze extends org.bukkit.craftbukkit.entity.CraftMonster implements org.bukkit.entity.Blaze {

    public CraftBlaze(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftBlaze(server, entity)}. */
    public CraftBlaze(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.Blaze entity) { super(server, entity); }
}

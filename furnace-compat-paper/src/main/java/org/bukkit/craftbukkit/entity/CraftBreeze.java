// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** BREEZE 의 감싸개(Paper CraftBreeze 이름·상위). */
public class CraftBreeze extends org.bukkit.craftbukkit.entity.CraftMonster implements org.bukkit.entity.Breeze {

    public CraftBreeze(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftBreeze(server, entity)}. */
    public CraftBreeze(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.breeze.Breeze entity) { super(server, entity); }
}

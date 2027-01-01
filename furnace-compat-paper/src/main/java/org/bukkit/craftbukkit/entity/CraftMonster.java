// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** Paper 1.21.1 CraftMonster 와 같은 자리의 중간 계층(T-264). */
public class CraftMonster extends org.bukkit.craftbukkit.entity.CraftCreature implements org.bukkit.entity.Monster, org.bukkit.craftbukkit.entity.CraftEnemy {

    public CraftMonster(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftMonster(server, entity)}. */
    public CraftMonster(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.Monster entity) { super(server, entity); }
}

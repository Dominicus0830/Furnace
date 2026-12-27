// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** Paper 1.21.1 CraftIllager 와 같은 자리의 중간 계층(T-264). */
public class CraftIllager extends org.bukkit.craftbukkit.entity.CraftRaider implements org.bukkit.entity.Illager {

    public CraftIllager(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftIllager(server, entity)}. */
    public CraftIllager(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.AbstractIllager entity) { super(server, entity); }
}

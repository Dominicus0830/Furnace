// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** HUSK 의 감싸개(Paper CraftHusk 이름·상위). */
public class CraftHusk extends org.bukkit.craftbukkit.entity.CraftZombie implements org.bukkit.entity.Husk {

    public CraftHusk(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftHusk(server, entity)}. */
    public CraftHusk(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.Husk entity) { super(server, entity); }
}

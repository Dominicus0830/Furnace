// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** MULE 의 감싸개(Paper CraftMule 이름·상위). */
public class CraftMule extends org.bukkit.craftbukkit.entity.CraftChestedHorse implements org.bukkit.entity.Mule {

    public CraftMule(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftMule(server, entity)}. */
    public CraftMule(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.horse.Mule entity) { super(server, entity); }
}

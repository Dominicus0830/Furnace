// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** MINECART 의 감싸개(Paper CraftMinecartRideable 이름·상위). */
public class CraftMinecartRideable extends org.bukkit.craftbukkit.entity.CraftMinecart implements org.bukkit.entity.minecart.RideableMinecart {

    public CraftMinecartRideable(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftMinecartRideable(server, entity)}. */
    public CraftMinecartRideable(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.vehicle.AbstractMinecart entity) { super(server, entity); }
}

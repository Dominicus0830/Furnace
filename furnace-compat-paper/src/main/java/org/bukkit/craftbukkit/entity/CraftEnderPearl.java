// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** ENDER_PEARL 의 감싸개(Paper CraftEnderPearl 이름·상위). */
public class CraftEnderPearl extends org.bukkit.craftbukkit.entity.CraftThrowableProjectile implements org.bukkit.entity.EnderPearl {

    public CraftEnderPearl(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftEnderPearl(server, entity)}. */
    public CraftEnderPearl(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.projectile.ThrownEnderpearl entity) { super(server, entity); }
}

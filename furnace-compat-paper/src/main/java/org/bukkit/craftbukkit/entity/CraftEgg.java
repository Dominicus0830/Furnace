// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** EGG 의 감싸개(Paper CraftEgg 이름·상위). */
public class CraftEgg extends org.bukkit.craftbukkit.entity.CraftThrowableProjectile implements org.bukkit.entity.Egg {

    public CraftEgg(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftEgg(server, entity)}. */
    public CraftEgg(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.projectile.ThrownEgg entity) { super(server, entity); }
}

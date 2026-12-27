// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** SNOWBALL 의 감싸개(Paper CraftSnowball 이름·상위). */
public class CraftSnowball extends org.bukkit.craftbukkit.entity.CraftThrowableProjectile implements org.bukkit.entity.Snowball {

    public CraftSnowball(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftSnowball(server, entity)}. */
    public CraftSnowball(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.projectile.Snowball entity) { super(server, entity); }
}

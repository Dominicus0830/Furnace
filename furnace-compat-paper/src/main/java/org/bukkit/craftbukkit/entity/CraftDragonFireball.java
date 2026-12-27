// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** DRAGON_FIREBALL 의 감싸개(Paper CraftDragonFireball 이름·상위). */
public class CraftDragonFireball extends org.bukkit.craftbukkit.entity.CraftFireball implements org.bukkit.entity.DragonFireball {

    public CraftDragonFireball(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftDragonFireball(server, entity)}. */
    public CraftDragonFireball(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.projectile.DragonFireball entity) { super(server, entity); }
}

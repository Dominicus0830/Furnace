// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** SMALL_FIREBALL 의 감싸개(Paper CraftSmallFireball 이름·상위). */
public class CraftSmallFireball extends org.bukkit.craftbukkit.entity.CraftSizedFireball implements org.bukkit.entity.SmallFireball {

    public CraftSmallFireball(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftSmallFireball(server, entity)}. */
    public CraftSmallFireball(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.projectile.SmallFireball entity) { super(server, entity); }
}

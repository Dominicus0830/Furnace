// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** EXPERIENCE_BOTTLE 의 감싸개(Paper CraftThrownExpBottle 이름·상위). */
public class CraftThrownExpBottle extends org.bukkit.craftbukkit.entity.CraftThrowableProjectile implements org.bukkit.entity.ThrownExpBottle {

    public CraftThrownExpBottle(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftThrownExpBottle(server, entity)}. */
    public CraftThrownExpBottle(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.projectile.ThrownExperienceBottle entity) { super(server, entity); }
}

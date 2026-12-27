// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** SQUID 의 감싸개(Paper CraftSquid 이름·상위). */
public class CraftSquid extends org.bukkit.craftbukkit.entity.CraftWaterMob implements org.bukkit.entity.Squid {

    public CraftSquid(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftSquid(server, entity)}. */
    public CraftSquid(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.Squid entity) { super(server, entity); }
}

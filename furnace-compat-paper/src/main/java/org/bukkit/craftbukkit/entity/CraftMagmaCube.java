// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** MAGMA_CUBE 의 감싸개(Paper CraftMagmaCube 이름·상위). */
public class CraftMagmaCube extends org.bukkit.craftbukkit.entity.CraftSlime implements org.bukkit.entity.MagmaCube {

    public CraftMagmaCube(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftMagmaCube(server, entity)}. */
    public CraftMagmaCube(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.MagmaCube entity) { super(server, entity); }
}

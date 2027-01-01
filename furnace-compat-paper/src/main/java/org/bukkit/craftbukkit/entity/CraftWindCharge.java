// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** WIND_CHARGE 의 감싸개(Paper CraftWindCharge 이름·상위). */
public class CraftWindCharge extends org.bukkit.craftbukkit.entity.CraftAbstractWindCharge implements org.bukkit.entity.WindCharge {

    public CraftWindCharge(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftWindCharge(server, entity)}. */
    public CraftWindCharge(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.projectile.windcharge.WindCharge entity) { super(server, entity); }
}

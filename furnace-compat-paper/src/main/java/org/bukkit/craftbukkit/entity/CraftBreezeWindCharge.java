// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** BREEZE_WIND_CHARGE 의 감싸개(Paper CraftBreezeWindCharge 이름·상위). */
public class CraftBreezeWindCharge extends org.bukkit.craftbukkit.entity.CraftAbstractWindCharge implements org.bukkit.entity.BreezeWindCharge {

    public CraftBreezeWindCharge(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftBreezeWindCharge(server, entity)}. */
    public CraftBreezeWindCharge(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.projectile.windcharge.BreezeWindCharge entity) { super(server, entity); }
}

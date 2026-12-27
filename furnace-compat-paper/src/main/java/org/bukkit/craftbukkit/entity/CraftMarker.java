// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** MARKER 의 감싸개(Paper CraftMarker 이름·상위). */
public class CraftMarker extends org.bukkit.craftbukkit.entity.CraftEntity implements org.bukkit.entity.Marker {

    public CraftMarker(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftMarker(server, entity)}. */
    public CraftMarker(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.Marker entity) { super(server, entity); }
}

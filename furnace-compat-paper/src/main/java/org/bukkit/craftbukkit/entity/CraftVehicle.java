// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** Paper 1.21.1 CraftVehicle 와 같은 자리의 중간 계층(T-264). */
public abstract class CraftVehicle extends org.bukkit.craftbukkit.entity.CraftEntity implements org.bukkit.entity.Vehicle {

    protected CraftVehicle(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftVehicle(server, entity)}. */
    public CraftVehicle(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.Entity entity) { super(server, entity); }
}

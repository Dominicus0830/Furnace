// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** Paper 1.21.1 CraftFlying 와 같은 자리의 중간 계층(T-264). */
public class CraftFlying extends org.bukkit.craftbukkit.entity.CraftMob implements org.bukkit.entity.Flying {

    public CraftFlying(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftFlying(server, entity)}. */
    public CraftFlying(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.FlyingMob entity) { super(server, entity); }
}

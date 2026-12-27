// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** Paper 1.20.1 CraftWaterMob 와 같은 자리의 중간 계층(T-264). */
public class CraftWaterMob extends org.bukkit.craftbukkit.entity.CraftCreature implements org.bukkit.entity.WaterMob {

    public CraftWaterMob(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftWaterMob(server, entity)}. */
    public CraftWaterMob(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.WaterAnimal entity) { super(server, entity); }
}

// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** COW 의 감싸개(Paper CraftCow 이름·상위). */
public class CraftCow extends org.bukkit.craftbukkit.entity.CraftAnimals implements org.bukkit.entity.Cow {

    public CraftCow(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftCow(server, entity)}. */
    public CraftCow(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.Cow entity) { super(server, entity); }
}

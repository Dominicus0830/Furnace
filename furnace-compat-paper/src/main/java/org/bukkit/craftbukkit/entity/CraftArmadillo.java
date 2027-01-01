// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** ARMADILLO 의 감싸개(Paper CraftArmadillo 이름·상위). */
public class CraftArmadillo extends org.bukkit.craftbukkit.entity.CraftAnimals implements org.bukkit.entity.Armadillo {

    public CraftArmadillo(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftArmadillo(server, entity)}. */
    public CraftArmadillo(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.armadillo.Armadillo entity) { super(server, entity); }
}

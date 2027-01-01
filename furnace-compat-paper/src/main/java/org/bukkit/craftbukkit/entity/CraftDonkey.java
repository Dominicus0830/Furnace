// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** DONKEY 의 감싸개(Paper CraftDonkey 이름·상위). */
public class CraftDonkey extends org.bukkit.craftbukkit.entity.CraftChestedHorse implements org.bukkit.entity.Donkey {

    public CraftDonkey(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftDonkey(server, entity)}. */
    public CraftDonkey(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.horse.Donkey entity) { super(server, entity); }
}

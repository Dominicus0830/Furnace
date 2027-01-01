// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** ZOMBIE_HORSE 의 감싸개(Paper CraftZombieHorse 이름·상위). */
public class CraftZombieHorse extends org.bukkit.craftbukkit.entity.CraftAbstractHorse implements org.bukkit.entity.ZombieHorse {

    public CraftZombieHorse(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftZombieHorse(server, entity)}. */
    public CraftZombieHorse(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.horse.ZombieHorse entity) { super(server, entity); }
}

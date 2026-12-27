package org.bukkit.craftbukkit.entity;

import org.bukkit.entity.EntityType;
import org.domi.furnace.api.entity.VehicleState;
import org.domi.furnace.compat.paper.EntityStates;

/**
 * SPAWNER_MINECART 의 감싸개(Paper CraftMinecartMobSpawner). 값은 서버 수레의 BaseSpawner 필드를 그대로 읽고 쓴다(범위 검사는 Paper 와 같은 두 setter 만).
 */
final class CraftMinecartMobSpawner extends org.bukkit.craftbukkit.entity.CraftMinecart implements org.bukkit.entity.minecart.SpawnerMinecart {

    private static final Class<VehicleState> V = VehicleState.class;

    public CraftMinecartMobSpawner(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftMinecartMobSpawner(server, entity)}. */
    public CraftMinecartMobSpawner(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.vehicle.MinecartSpawner entity) { super(server, entity); }

    private int get(String key, int fallback) { return EntityStates.read(furnaceHandle(), V, s -> s.minecartSpawnerInt(key), fallback, "SpawnerMinecart#get" + key); }

    private void set(String key, int v) { EntityStates.write(furnaceHandle(), V, s -> s.setMinecartSpawnerInt(key, v), "SpawnerMinecart#set" + key); }

    @Override
    public String toString() { return "CraftMinecartMobSpawner"; }
}

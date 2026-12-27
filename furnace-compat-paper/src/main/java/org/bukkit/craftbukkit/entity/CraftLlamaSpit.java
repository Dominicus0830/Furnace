// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** LLAMA_SPIT 의 감싸개(Paper CraftLlamaSpit 이름·상위). */
public class CraftLlamaSpit extends org.bukkit.craftbukkit.entity.AbstractProjectile implements org.bukkit.entity.LlamaSpit {

    public CraftLlamaSpit(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftLlamaSpit(server, entity)}. */
    public CraftLlamaSpit(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.projectile.LlamaSpit entity) { super(server, entity); }
}

// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** TRADER_LLAMA 의 감싸개(Paper CraftTraderLlama 이름·상위). */
public class CraftTraderLlama extends org.bukkit.craftbukkit.entity.CraftLlama implements org.bukkit.entity.TraderLlama {

    public CraftTraderLlama(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftTraderLlama(server, entity)}. */
    public CraftTraderLlama(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.horse.TraderLlama entity) { super(server, entity); }
}

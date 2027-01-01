// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** CAVE_SPIDER 의 감싸개(Paper CraftCaveSpider 이름·상위). */
public class CraftCaveSpider extends org.bukkit.craftbukkit.entity.CraftSpider implements org.bukkit.entity.CaveSpider {

    public CraftCaveSpider(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftCaveSpider(server, entity)}. */
    public CraftCaveSpider(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.CaveSpider entity) { super(server, entity); }
}

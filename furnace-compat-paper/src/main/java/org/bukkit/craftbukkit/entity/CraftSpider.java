// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** SPIDER 의 감싸개(Paper CraftSpider 이름·상위). */
public class CraftSpider extends org.bukkit.craftbukkit.entity.CraftMonster implements org.bukkit.entity.Spider {

    public CraftSpider(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftSpider(server, entity)}. */
    public CraftSpider(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.Spider entity) { super(server, entity); }
}

// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** SILVERFISH 의 감싸개(Paper CraftSilverfish 이름·상위). */
public class CraftSilverfish extends org.bukkit.craftbukkit.entity.CraftMonster implements org.bukkit.entity.Silverfish {

    public CraftSilverfish(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftSilverfish(server, entity)}. */
    public CraftSilverfish(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.Silverfish entity) { super(server, entity); }
}

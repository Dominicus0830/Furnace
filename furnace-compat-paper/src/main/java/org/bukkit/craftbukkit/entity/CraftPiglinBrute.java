// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** PIGLIN_BRUTE 의 감싸개(Paper CraftPiglinBrute 이름·상위). */
public class CraftPiglinBrute extends org.bukkit.craftbukkit.entity.CraftPiglinAbstract implements org.bukkit.entity.PiglinBrute {

    public CraftPiglinBrute(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftPiglinBrute(server, entity)}. */
    public CraftPiglinBrute(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.piglin.PiglinBrute entity) { super(server, entity); }
}

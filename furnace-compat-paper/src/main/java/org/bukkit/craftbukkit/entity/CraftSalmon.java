// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** SALMON 의 감싸개(Paper CraftSalmon 이름·상위). */
public class CraftSalmon extends io.papermc.paper.entity.PaperSchoolableFish implements org.bukkit.entity.Salmon {

    public CraftSalmon(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftSalmon(server, entity)}. */
    public CraftSalmon(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.Salmon entity) { super(server, entity); }
}

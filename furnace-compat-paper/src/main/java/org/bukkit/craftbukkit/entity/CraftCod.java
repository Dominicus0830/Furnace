// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** COD 의 감싸개(Paper CraftCod 이름·상위). */
public class CraftCod extends io.papermc.paper.entity.PaperSchoolableFish implements org.bukkit.entity.Cod {

    public CraftCod(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftCod(server, entity)}. */
    public CraftCod(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.Cod entity) { super(server, entity); }
}

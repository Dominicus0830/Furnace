// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package io.papermc.paper.entity;

/** Paper 1.21.1 PaperSchoolableFish 와 같은 자리의 중간 계층(T-264). */
public class PaperSchoolableFish extends org.bukkit.craftbukkit.entity.CraftFish implements io.papermc.paper.entity.SchoolableFish {

    public PaperSchoolableFish(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code PaperSchoolableFish(server, entity)}. */
    public PaperSchoolableFish(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.AbstractSchoolingFish entity) { super(server, entity); }
}

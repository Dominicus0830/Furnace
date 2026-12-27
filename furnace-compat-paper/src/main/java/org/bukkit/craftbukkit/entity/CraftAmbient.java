// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** Paper 1.21.1 CraftAmbient 와 같은 자리의 중간 계층(T-264). */
public class CraftAmbient extends org.bukkit.craftbukkit.entity.CraftMob implements org.bukkit.entity.Ambient {

    public CraftAmbient(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftAmbient(server, entity)}. */
    public CraftAmbient(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.ambient.AmbientCreature entity) { super(server, entity); }
}

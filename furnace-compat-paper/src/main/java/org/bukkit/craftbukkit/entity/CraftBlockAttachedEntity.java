// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** Paper 1.21.1 CraftBlockAttachedEntity 와 같은 자리의 중간 계층(T-264). */
public class CraftBlockAttachedEntity extends org.bukkit.craftbukkit.entity.CraftEntity {

    public CraftBlockAttachedEntity(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftBlockAttachedEntity(server, entity)}. */
    public CraftBlockAttachedEntity(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.decoration.BlockAttachedEntity entity) { super(server, entity); }
}

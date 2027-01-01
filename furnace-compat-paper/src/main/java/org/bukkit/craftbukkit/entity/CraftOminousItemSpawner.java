// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

/** OMINOUS_ITEM_SPAWNER 의 감싸개(Paper CraftOminousItemSpawner 이름·상위). */
public class CraftOminousItemSpawner extends org.bukkit.craftbukkit.entity.CraftEntity implements org.bukkit.entity.OminousItemSpawner {

    public CraftOminousItemSpawner(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftOminousItemSpawner(server, entity)}. */
    public CraftOminousItemSpawner(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.OminousItemSpawner entity) { super(server, entity); }

    private static final Class<org.domi.furnace.api.entity.ObjectState> O = org.domi.furnace.api.entity.ObjectState.class;

    @Override
    public org.bukkit.inventory.ItemStack getItem() {
        var now = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), O, org.domi.furnace.api.entity.ObjectState::ominousItem, org.domi.furnace.api.item.ItemStack.EMPTY, "OminousItemSpawner#getItem");
        return org.domi.furnace.compat.paper.CompatItems.copyOf(now);
    }

    @Override
    public void setItem(org.bukkit.inventory.ItemStack item) {
        org.domi.furnace.api.item.ItemStack f = item == null ? org.domi.furnace.api.item.ItemStack.EMPTY : org.domi.furnace.compat.paper.CompatItems.toFurnace(item);
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), O, s -> s.setOminousItem(f), "OminousItemSpawner#setItem");
    }

    @Override
    public long getSpawnItemAfterTicks() {
        return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), O, org.domi.furnace.api.entity.ObjectState::ominousSpawnItemAfterTicks, 0L, "OminousItemSpawner#getSpawnItemAfterTicks");
    }

    @Override
    public void setSpawnItemAfterTicks(long ticks) {
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), O, s -> s.setOminousSpawnItemAfterTicks(ticks), "OminousItemSpawner#setSpawnItemAfterTicks");
    }
}

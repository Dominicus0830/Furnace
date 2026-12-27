package org.bukkit.craftbukkit.entity;

/** PILLAGER 의 감싸개(Paper CraftPillager 이름·상위). */
public class CraftPillager extends org.bukkit.craftbukkit.entity.CraftIllager implements org.bukkit.entity.Pillager, com.destroystokyo.paper.entity.CraftRangedEntity {

    public CraftPillager(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftPillager(server, entity)}. */
    public CraftPillager(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.Pillager entity) { super(server, entity); }

    @Override
    public org.bukkit.inventory.Inventory getInventory() { return org.domi.furnace.compat.paper.EntityInventories.of(this, furnaceHandle()); }
}

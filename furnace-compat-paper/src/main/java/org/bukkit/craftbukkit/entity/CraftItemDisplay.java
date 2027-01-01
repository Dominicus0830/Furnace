package org.bukkit.craftbukkit.entity;

import com.google.common.base.Preconditions;
import org.domi.furnace.api.entity.DisplayState;
import org.domi.furnace.compat.paper.EntityStates;

/** ITEM_DISPLAY 의 감싸개(Paper CraftItemDisplay). */
public class CraftItemDisplay extends org.bukkit.craftbukkit.entity.CraftDisplay implements org.bukkit.entity.ItemDisplay {

    public CraftItemDisplay(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftItemDisplay(server, entity)}. */
    public CraftItemDisplay(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.Display.ItemDisplay entity) { super(server, entity); }

    @Override
    public String toString() { return "CraftItemDisplay"; }

    @Override
    public org.bukkit.inventory.ItemStack getItemStack() {
        var now = EntityStates.read(furnaceHandle(), S, DisplayState::itemDisplayItem, org.domi.furnace.api.item.ItemStack.EMPTY, "ItemDisplay#getItemStack");
        return org.bukkit.craftbukkit.inventory.CraftItemStack.asBukkitCopy(net.minecraft.world.item.ItemStack.fromFurnace(now, now.amount()));
    }

    @Override
    public void setItemStack(org.bukkit.inventory.ItemStack item) {
        org.domi.furnace.api.item.ItemStack f = item == null ? org.domi.furnace.api.item.ItemStack.EMPTY : org.domi.furnace.compat.paper.CompatItems.toFurnace(item);
        EntityStates.write(furnaceHandle(), S, s -> s.setItemDisplayItem(f), "ItemDisplay#setItemStack");
    }

    @Override
    public org.bukkit.entity.ItemDisplay.ItemDisplayTransform getItemDisplayTransform() {
        return org.bukkit.entity.ItemDisplay.ItemDisplayTransform.values()[EntityStates.read(furnaceHandle(), S, DisplayState::itemDisplayTransform, 0, "ItemDisplay#getItemDisplayTransform")];
    }

    @Override
    public void setItemDisplayTransform(org.bukkit.entity.ItemDisplay.ItemDisplayTransform display) {
        Preconditions.checkArgument(display != null, "Display cannot be null");
        int m = display.ordinal();
        EntityStates.write(furnaceHandle(), S, s -> s.setItemDisplayTransform(m), "ItemDisplay#setItemDisplayTransform");
    }
}

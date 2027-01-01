package org.bukkit.craftbukkit.entity;

import org.domi.furnace.compat.paper.EntityStates;

import org.domi.furnace.api.entity.MobState;

/** WITCH 의 감싸개(Paper CraftWitch 이름·상위). */
public class CraftWitch extends org.bukkit.craftbukkit.entity.CraftRaider implements org.bukkit.entity.Witch, com.destroystokyo.paper.entity.CraftRangedEntity {

    public CraftWitch(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftWitch(server, entity)}. */
    public CraftWitch(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.Witch entity) { super(server, entity); }

    private static final Class<MobState> M = MobState.class;

    @Override public boolean isDrinkingPotion() { return EntityStates.read(furnaceHandle(), M, MobState::witchDrinking, false, "Witch#isDrinkingPotion"); }

    @Override public int getPotionUseTimeLeft() { return EntityStates.read(furnaceHandle(), M, MobState::witchPotionUseTime, 0, "Witch#getPotionUseTimeLeft"); }

    @Override public void setPotionUseTimeLeft(int ticks) { EntityStates.write(furnaceHandle(), M, s -> s.setWitchPotionUseTime(ticks), "Witch#setPotionUseTimeLeft"); }

    @Override
    public org.bukkit.inventory.ItemStack getDrinkingPotion() {
        return org.domi.furnace.compat.paper.CompatItems.copyOf(EntityStates.read(furnaceHandle(), M, MobState::witchDrinkingPotion, org.domi.furnace.api.item.ItemStack.EMPTY, "Witch#getDrinkingPotion"));
    }

    @Override
    public void setDrinkingPotion(org.bukkit.inventory.ItemStack potion) {
        if (potion != null && !potion.getType().isEmpty()) com.google.common.base.Preconditions.checkArgument(potion.getType() == org.bukkit.Material.POTION, "must be potion, air, or null");
        var stack = org.domi.furnace.compat.paper.CompatItems.toFurnace(potion);
        EntityStates.write(furnaceHandle(), M, s -> s.setWitchDrinkingPotion(stack), "Witch#setDrinkingPotion");
    }
}

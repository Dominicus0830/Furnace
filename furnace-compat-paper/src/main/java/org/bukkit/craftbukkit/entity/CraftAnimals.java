package org.bukkit.craftbukkit.entity;

import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** 동물(CraftBukkit 계층 칸). 몸통은 Paper CraftAnimals 그대로. */
public abstract class CraftAnimals extends CraftAgeable implements org.bukkit.entity.Animals {

    /** 하위 종류가 부른다. */
    protected CraftAnimals(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftAnimals(server, entity)}. */
    public CraftAnimals(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.Animal entity) { super(server, entity); }

    @Override
    public java.util.UUID getBreedCause() { return EntityStates.read(furnaceHandle(), MobState.class, MobState::loveCause, null, "Animals#getBreedCause"); }

    @Override
    public void setBreedCause(java.util.UUID uuid) { EntityStates.write(furnaceHandle(), MobState.class, s -> s.setLoveCause(uuid), "Animals#setBreedCause"); }

    @Override
    public boolean isLoveMode() { return getLoveModeTicks() > 0; }

    @Override
    public int getLoveModeTicks() { return EntityStates.read(furnaceHandle(), MobState.class, MobState::loveTicks, 0, "Animals#getLoveModeTicks"); }

    @Override
    public void setLoveModeTicks(int ticks) {
        if (ticks < 0) throw new IllegalArgumentException("Love mode ticks must be positive or 0");
        EntityStates.write(furnaceHandle(), MobState.class, s -> s.setLoveTicks(ticks), "Animals#setLoveModeTicks");
    }

    /** Paper: isFood(CraftItemStack.asNMSCopy(stack)) — null 은 빈 아이템. */
    @Override
    public boolean isBreedItem(org.bukkit.inventory.ItemStack stack) {
        var item = stack == null ? null : org.domi.furnace.compat.paper.CompatItems.toFurnace(stack);
        return EntityStates.read(furnaceHandle(), MobState.class, s -> s.breedItem(item), false, "Animals#isBreedItem");
    }

    @Override
    public boolean isBreedItem(org.bukkit.Material material) { return isBreedItem(new org.bukkit.inventory.ItemStack(material)); }
}

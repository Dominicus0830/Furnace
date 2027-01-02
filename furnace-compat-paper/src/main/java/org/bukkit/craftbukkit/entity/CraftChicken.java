package org.bukkit.craftbukkit.entity;

import org.bukkit.entity.Chicken;

import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** CHICKEN 의 감싸개(Paper CraftChicken 이름·상위). */
public class CraftChicken extends org.bukkit.craftbukkit.entity.CraftAnimals implements org.bukkit.entity.Chicken {

    public CraftChicken(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftChicken(server, entity)}. */
    public CraftChicken(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.Chicken entity) { super(server, entity); }

    @Override public int getEggLayTime() { return EntityStates.read(furnaceHandle(), MobState.class, MobState::chickenEggLayTime, 0, "Chicken#getEggLayTime"); }

    @Override public void setEggLayTime(int eggLayTime) { EntityStates.write(furnaceHandle(), MobState.class, s -> s.setChickenEggLayTime(eggLayTime), "Chicken#setEggLayTime"); }

    @Override public boolean isChickenJockey() { return EntityStates.read(furnaceHandle(), MobState.class, MobState::chickenJockey, false, "Chicken#isChickenJockey"); }

    @Override public void setIsChickenJockey(boolean isChickenJockey) { EntityStates.write(furnaceHandle(), MobState.class, s -> s.setChickenJockey(isChickenJockey), "Chicken#setIsChickenJockey"); }

    // 서버 Chicken 에는 아직 변종 상태가 없다(animal 묶음 몫) — 늘 temperate 로 읽고, 바꾸기는 지원 안 함으로 알린다.
    @Override
    public Chicken.Variant getVariant() { return Chicken.Variant.TEMPERATE; }

    @Override
    public void setVariant(Chicken.Variant variant) {
        throw new UnsupportedOperationException("Furnace does not support Chicken#setVariant yet");
    }

    /** Paper CraftChicken.CraftVariant. */
    public static class CraftVariant implements Chicken.Variant {
        private final org.bukkit.NamespacedKey key;
        public CraftVariant(org.bukkit.NamespacedKey key) { this.key = key; }
        @Override public org.bukkit.NamespacedKey getKey() { return key; }
        @Override public String toString() { return key.toString(); }
        @Override public boolean equals(Object o) { return this == o || o instanceof CraftVariant v && key.equals(v.key); }
        @Override public int hashCode() { return key.hashCode(); }
    }
}

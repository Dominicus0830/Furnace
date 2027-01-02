package org.bukkit.craftbukkit.entity;

import org.bukkit.entity.Pig;

/** 돼지. */
public class CraftPig extends CraftAnimals implements org.bukkit.entity.Pig {

    /** 호환 모듈 전용(Compat 캐시가 만든다). */
    public CraftPig(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftPig(server, entity)}. */
    public CraftPig(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.Pig entity) { super(server, entity); }

    private static final Class<org.domi.furnace.api.entity.MobState> M = org.domi.furnace.api.entity.MobState.class;

    @Override
    public boolean hasSaddle() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::steerSaddle, false, "Pig#hasSaddle"); }

    @Override
    public void setSaddle(boolean saddled) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setSteerSaddle(saddled), "Pig#setSaddle"); }

    @Override
    public int getBoostTicks() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::steerBoostTicks, 0, "Pig#getBoostTicks"); }

    @Override
    public void setBoostTicks(int ticks) {
        com.google.common.base.Preconditions.checkArgument(ticks >= 0, "ticks must be >= 0");
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setSteerBoostTicks(ticks), "Pig#setBoostTicks");
    }

    @Override
    public int getCurrentBoostTicks() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::steerCurrentBoostTicks, 0, "Pig#getCurrentBoostTicks"); }

    @Override
    public void setCurrentBoostTicks(int ticks) {
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setSteerCurrentBoostTicks(ticks), "Pig#setCurrentBoostTicks");
    }

    @Override
    public org.bukkit.Material getSteerMaterial() { return org.bukkit.Material.CARROT_ON_A_STICK; }

    // 서버 Pig 에는 아직 변종 상태가 없다(animal 묶음 몫) — 늘 temperate 로 읽고, 바꾸기는 지원 안 함으로 알린다.
    @Override
    public Pig.Variant getVariant() { return Pig.Variant.TEMPERATE; }

    @Override
    public void setVariant(Pig.Variant variant) {
        throw new UnsupportedOperationException("Furnace does not support Pig#setVariant yet");
    }

    /** Paper CraftPig.CraftVariant. */
    public static class CraftVariant implements Pig.Variant {
        private final org.bukkit.NamespacedKey key;
        public CraftVariant(org.bukkit.NamespacedKey key) { this.key = key; }
        @Override public org.bukkit.NamespacedKey getKey() { return key; }
        @Override public String toString() { return key.toString(); }
        @Override public boolean equals(Object o) { return this == o || o instanceof CraftVariant v && key.equals(v.key); }
        @Override public int hashCode() { return key.hashCode(); }
    }
}

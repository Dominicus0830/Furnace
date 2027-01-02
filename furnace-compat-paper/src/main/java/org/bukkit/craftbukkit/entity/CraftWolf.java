package org.bukkit.craftbukkit.entity;

import com.google.common.base.Preconditions;
import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

public class CraftWolf extends org.bukkit.craftbukkit.entity.CraftTameableAnimal implements org.bukkit.entity.Wolf {

    private static final Class<MobState> M = MobState.class;

    public CraftWolf(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftWolf(server, entity)}. */
    public CraftWolf(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.wolf.Wolf entity) { super(server, entity); }

    @Override
    public boolean isAngry() { return EntityStates.read(furnaceHandle(), M, MobState::angerTime, 0, "Wolf#isAngry") > 0; }

    @Override
    public void setAngry(boolean angry) { EntityStates.write(furnaceHandle(), M, s -> s.setAngry(angry), "Wolf#setAngry"); }

    @Override
    public org.bukkit.DyeColor getCollarColor() {
        return org.bukkit.DyeColor.getByWoolData((byte) (int) EntityStates.read(furnaceHandle(), M, MobState::collarColor, 14, "Wolf#getCollarColor"));
    }

    @Override
    public void setCollarColor(org.bukkit.DyeColor color) {
        int id = color.getWoolData();
        EntityStates.write(furnaceHandle(), M, s -> s.setCollarColor(id), "Wolf#setCollarColor");
    }

    @Override
    public boolean isWet() { return EntityStates.read(furnaceHandle(), M, MobState::wolfWet, false, "Wolf#isWet"); }

    @Override
    public float getTailAngle() { return EntityStates.read(furnaceHandle(), M, MobState::wolfTailAngle, (float) Math.PI / 5F, "Wolf#getTailAngle"); }

    @Override
    public boolean isInterested() { return EntityStates.read(furnaceHandle(), M, MobState::wolfInterested, false, "Wolf#isInterested"); }

    @Override
    public void setInterested(boolean interested) { EntityStates.write(furnaceHandle(), M, s -> s.setWolfInterested(interested), "Wolf#setInterested"); }

    @Override
    public Variant getVariant() {
        return org.bukkit.Registry.WOLF_VARIANT.getOrThrow(CraftVillager.key(EntityStates.read(furnaceHandle(), M, MobState::wolfVariant, "minecraft:pale", "Wolf#getVariant")));
    }

    @Override
    public void setVariant(Variant variant) {
        Preconditions.checkArgument(variant != null, "variant");
        String key = variant.getKey().toString();
        EntityStates.write(furnaceHandle(), M, s -> s.setWolfVariant(key), "Wolf#setVariant");
    }

    /** Paper CraftWolf.CraftVariant: 늑대 변종 하나. 키마다 한 객체. 문자열은 키 전체. */
    public static class CraftVariant implements Variant, org.bukkit.craftbukkit.util.Handleable<net.minecraft.world.entity.animal.wolf.WolfVariant> {

        private final org.bukkit.NamespacedKey key;
        private final net.minecraft.world.entity.animal.wolf.WolfVariant variant;

        /** Paper 와 같은 생성자. handle 이 null 이면 getHandle 이 같은 키의 NMS 값을 서버 레지스트리에서 찾는다. */
        public CraftVariant(org.bukkit.NamespacedKey key, net.minecraft.world.entity.animal.wolf.WolfVariant variant) {
            this.key = key;
            this.variant = variant;
        }

        /** 같은 키의 NMS 값(Paper 는 만들 때 받은 값 — Furnace 는 서버 레지스트리에서 키로 찾는다). */
        @Override
        public net.minecraft.world.entity.animal.wolf.WolfVariant getHandle() {
            if (variant != null) return variant;
            return (net.minecraft.world.entity.animal.wolf.WolfVariant) org.domi.furnace.compat.nms.CraftConvert.bukkitToMinecraft(this, net.minecraft.core.registries.Registries.WOLF_VARIANT, "CraftWolf.CraftVariant#getHandle");
        }

        @Override
        public org.bukkit.NamespacedKey getKey() { return key; }

        @Override
        public String toString() { return key.toString(); }

        @Override
        public boolean equals(Object other) {
            return this == other || other instanceof CraftVariant t && key.equals(t.key);
        }

        @Override
        public int hashCode() { return key.hashCode(); }
    }

    // 서버 늑대에는 아직 소리 변종 상태가 없다(animal 묶음 몫) — 늘 classic.
    @Override
    public SoundVariant getSoundVariant() { return SoundVariant.CLASSIC; }

    @Override
    public void setSoundVariant(SoundVariant variant) {
        throw new UnsupportedOperationException("Furnace does not support Wolf#setSoundVariant yet");
    }

    /** Paper CraftWolf.CraftSoundVariant. */
    public static class CraftSoundVariant implements SoundVariant {
        private final org.bukkit.NamespacedKey key;
        public CraftSoundVariant(org.bukkit.NamespacedKey key) { this.key = key; }
        @Override public org.bukkit.NamespacedKey getKey() { return key; }
        @Override public String toString() { return key.toString(); }
        @Override public boolean equals(Object o) { return this == o || o instanceof CraftSoundVariant v && key.equals(v.key); }
        @Override public int hashCode() { return key.hashCode(); }
    }
}

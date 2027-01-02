package org.bukkit.craftbukkit.entity;

import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** FROG 의 감싸개(Paper CraftFrog 이름·상위). */
public class CraftFrog extends org.bukkit.craftbukkit.entity.CraftAnimals implements org.bukkit.entity.Frog {

    private static final Class<MobState> M = MobState.class;

    public CraftFrog(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftFrog(server, entity)}. */
    public CraftFrog(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.frog.Frog entity) { super(server, entity); }

    @Override
    public org.bukkit.entity.Entity getTongueTarget() {
        java.util.UUID id = EntityStates.read(furnaceHandle(), M, MobState::frogTongueTarget, null, "Frog#getTongueTarget");
        return id == null ? null : org.bukkit.Bukkit.getEntity(id);
    }

    @Override
    public void setTongueTarget(org.bukkit.entity.Entity target) {
        java.util.UUID id = target == null ? null : target.getUniqueId();
        EntityStates.write(furnaceHandle(), M, s -> s.setFrogTongueTarget(id), "Frog#setTongueTarget");
    }

    @Override
    public Variant getVariant() {
        return org.bukkit.Registry.FROG_VARIANT.getOrThrow(CraftVillager.key(EntityStates.read(furnaceHandle(), M, MobState::frogVariant, "minecraft:temperate", "Frog#getVariant")));
    }

    @Override
    public void setVariant(Variant variant) {
        com.google.common.base.Preconditions.checkArgument(variant != null, "variant");
        String key = variant.getKey().toString();
        EntityStates.write(furnaceHandle(), M, s -> s.setFrogVariant(key), "Frog#setVariant");
    }

    /** Paper CraftFrog.CraftVariant: 개구리 변종 하나. 키마다 한 객체. 이름은 minecraft 값이면 대문자 경로, 아니면 키 전체. */
    public static class CraftVariant implements Variant, org.bukkit.craftbukkit.util.Handleable<net.minecraft.world.entity.animal.frog.FrogVariant> {

        private static int count;
        private final org.bukkit.NamespacedKey key;
        private final net.minecraft.world.entity.animal.frog.FrogVariant frogVariant;
        private final String name;
        private final int ordinal;

        /** Paper 와 같은 생성자. handle 이 null 이면 getHandle 이 같은 키의 NMS 값을 레지스트리에서 찾는다. ordinal 은 만든 차례. */
        public CraftVariant(org.bukkit.NamespacedKey key, net.minecraft.world.entity.animal.frog.FrogVariant handle) {
            this.key = key;
            this.frogVariant = handle;
            this.name = org.bukkit.NamespacedKey.MINECRAFT.equals(key.getNamespace()) ? key.getKey().toUpperCase(java.util.Locale.ROOT) : key.toString();
            this.ordinal = count++;
        }

        @Override
        public net.minecraft.world.entity.animal.frog.FrogVariant getHandle() {
            if (frogVariant != null) return frogVariant;
            return (net.minecraft.world.entity.animal.frog.FrogVariant) org.domi.furnace.compat.nms.CraftConvert.bukkitToMinecraft(this, net.minecraft.core.registries.Registries.FROG_VARIANT, "CraftFrog.CraftVariant#getHandle");
        }

        @Override
        public org.bukkit.NamespacedKey getKey() { return key; }

        @Override
        public int compareTo(Variant other) { return ordinal - other.ordinal(); }

        @Override
        public String name() { return name; }

        @Override
        public int ordinal() { return ordinal; }

        @Override
        public String toString() { return name; }

        @Override
        public boolean equals(Object other) {
            return this == other || other instanceof CraftVariant t && key.equals(t.key);
        }

        @Override
        public int hashCode() { return key.hashCode(); }
    }
}

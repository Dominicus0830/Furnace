package org.bukkit.craftbukkit.entity;

import com.google.common.base.Preconditions;
import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

public class CraftVillager extends org.bukkit.craftbukkit.entity.CraftAbstractVillager implements org.bukkit.entity.Villager {

    private static final Class<MobState> M = MobState.class;

    public CraftVillager(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    @Override
    public Profession getProfession() {
        return org.bukkit.Registry.VILLAGER_PROFESSION.getOrThrow(key(EntityStates.read(furnaceHandle(), M, MobState::villagerProfession, "minecraft:none", "Villager#getProfession")));
    }

    @Override
    public void setProfession(Profession profession) {
        Preconditions.checkArgument(profession != null, "Profession cannot be null");
        String key = profession.getKey().toString();
        EntityStates.write(furnaceHandle(), M, s -> s.setVillagerProfession(key), "Villager#setProfession");
    }

    @Override
    public Type getVillagerType() {
        return org.bukkit.Registry.VILLAGER_TYPE.getOrThrow(key(EntityStates.read(furnaceHandle(), M, MobState::villagerType, "minecraft:plains", "Villager#getVillagerType")));
    }

    @Override
    public void setVillagerType(Type type) {
        Preconditions.checkArgument(type != null, "Type cannot be null");
        String key = type.getKey().toString();
        EntityStates.write(furnaceHandle(), M, s -> s.setVillagerType(key), "Villager#setVillagerType");
    }

    @Override
    public int getVillagerLevel() { return EntityStates.read(furnaceHandle(), M, MobState::villagerLevel, 1, "Villager#getVillagerLevel"); }

    @Override
    public void setVillagerLevel(int level) {
        Preconditions.checkArgument(1 <= level && level <= 5, "level (%s) must be between [1, 5]", level);
        EntityStates.write(furnaceHandle(), M, s -> s.setVillagerLevel(level), "Villager#setVillagerLevel");
    }

    @Override
    public int getVillagerExperience() { return EntityStates.read(furnaceHandle(), M, MobState::villagerXp, 0, "Villager#getVillagerExperience"); }

    @Override
    public void setVillagerExperience(int experience) {
        Preconditions.checkArgument(experience >= 0, "Experience (%s) must be positive", experience);
        EntityStates.write(furnaceHandle(), M, s -> s.setVillagerXp(experience), "Villager#setVillagerExperience");
    }

    static org.bukkit.NamespacedKey key(String id) { return org.bukkit.NamespacedKey.fromString(id); }

    /** Paper CraftProfession: 주민 직업 하나. 키마다 한 객체({@link org.domi.furnace.compat.paper.KeyedValueRegistry}). 이름은 minecraft 값이면 대문자 경로, 아니면 키 전체. */
    public static class CraftProfession implements Profession, org.bukkit.craftbukkit.util.Handleable<net.minecraft.world.entity.npc.VillagerProfession> {

        private static int count;
        private final org.bukkit.NamespacedKey key;
        private final net.minecraft.world.entity.npc.VillagerProfession villagerProfession;
        private final String name;
        private final int ordinal;

        /** Paper 와 같은 생성자. handle 이 null 이면 getHandle 이 같은 키의 NMS 값을 서버 레지스트리에서 찾는다. ordinal 은 만든 차례. */
        public CraftProfession(org.bukkit.NamespacedKey key, net.minecraft.world.entity.npc.VillagerProfession handle) {
            this.key = key;
            this.villagerProfession = handle;
            this.name = org.bukkit.NamespacedKey.MINECRAFT.equals(key.getNamespace()) ? key.getKey().toUpperCase(java.util.Locale.ROOT) : key.toString();
            this.ordinal = count++;
        }

        /** 같은 키의 NMS 값(Paper 는 만들 때 받은 값 — Furnace 는 서버 레지스트리에서 키로 찾는다). */
        @Override
        public net.minecraft.world.entity.npc.VillagerProfession getHandle() {
            if (villagerProfession != null) return villagerProfession;
            return (net.minecraft.world.entity.npc.VillagerProfession) org.domi.furnace.compat.nms.CraftConvert.bukkitToMinecraft(this, net.minecraft.core.registries.Registries.VILLAGER_PROFESSION, "CraftVillager.CraftProfession#getHandle");
        }

        @Override
        public org.bukkit.NamespacedKey getKey() { return key; }

        @Override
        public int compareTo(Profession other) { return ordinal - other.ordinal(); }

        @Override
        public String name() { return name; }

        @Override
        public int ordinal() { return ordinal; }

        @Override
        public String toString() { return name; }

        @Override
        public boolean equals(Object other) {
            return this == other || other instanceof CraftProfession t && key.equals(t.key);
        }

        @Override
        public int hashCode() { return key.hashCode(); }
    }

    /** Paper CraftType: 주민 종류 하나. 키마다 한 객체({@link org.domi.furnace.compat.paper.KeyedValueRegistry}). 이름은 minecraft 값이면 대문자 경로, 아니면 키 전체. */
    public static class CraftType implements Type, org.bukkit.craftbukkit.util.Handleable<net.minecraft.world.entity.npc.VillagerType> {

        private static int count;
        private final org.bukkit.NamespacedKey key;
        private final net.minecraft.world.entity.npc.VillagerType villagerType;
        private final String name;
        private final int ordinal;

        /** Paper 와 같은 생성자. handle 이 null 이면 getHandle 이 같은 키의 NMS 값을 서버 레지스트리에서 찾는다. ordinal 은 만든 차례. */
        public CraftType(org.bukkit.NamespacedKey key, net.minecraft.world.entity.npc.VillagerType handle) {
            this.key = key;
            this.villagerType = handle;
            this.name = org.bukkit.NamespacedKey.MINECRAFT.equals(key.getNamespace()) ? key.getKey().toUpperCase(java.util.Locale.ROOT) : key.toString();
            this.ordinal = count++;
        }

        /** 같은 키의 NMS 값(Paper 는 만들 때 받은 값 — Furnace 는 서버 레지스트리에서 키로 찾는다). */
        @Override
        public net.minecraft.world.entity.npc.VillagerType getHandle() {
            if (villagerType != null) return villagerType;
            return (net.minecraft.world.entity.npc.VillagerType) org.domi.furnace.compat.nms.CraftConvert.bukkitToMinecraft(this, net.minecraft.core.registries.Registries.VILLAGER_TYPE, "CraftVillager.CraftType#getHandle");
        }

        @Override
        public org.bukkit.NamespacedKey getKey() { return key; }

        @Override
        public int compareTo(Type other) { return ordinal - other.ordinal(); }

        @Override
        public String name() { return name; }

        @Override
        public int ordinal() { return ordinal; }

        @Override
        public String toString() { return name; }

        @Override
        public boolean equals(Object other) {
            return this == other || other instanceof CraftType t && key.equals(t.key);
        }

        @Override
        public int hashCode() { return key.hashCode(); }
    }
}

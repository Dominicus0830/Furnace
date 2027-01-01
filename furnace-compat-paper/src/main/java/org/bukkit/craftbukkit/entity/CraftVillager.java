package org.bukkit.craftbukkit.entity;

import com.google.common.base.Preconditions;
import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

public class CraftVillager extends org.bukkit.craftbukkit.entity.CraftAbstractVillager implements org.bukkit.entity.Villager {

    private static final Class<MobState> M = MobState.class;

    public CraftVillager(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftVillager(server, entity)}. */
    public CraftVillager(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.npc.Villager entity) { super(server, entity); }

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

    @Override
    public boolean increaseLevel(int amount) {
        Preconditions.checkArgument(amount > 0, "Level earned must be positive");
        int level = getVillagerLevel() + amount;
        Preconditions.checkArgument(1 <= level && level <= 5, "Final level reached after the donation (%d) must be between [%d, %d]".formatted(level, 1, 5));
        return EntityStates.change(furnaceHandle(), M, s -> s.villagerIncreaseLevel(amount), false, "Villager#increaseLevel");
    }

    @Override
    public boolean addTrades(int amount) {
        Preconditions.checkArgument(amount > 0, "Number of trades unlocked must be positive");
        return EntityStates.change(furnaceHandle(), M, s -> s.villagerAddTrades(amount), false, "Villager#addTrades");
    }

    @Override
    public int getRestocksToday() { return EntityStates.read(furnaceHandle(), M, MobState::villagerRestocksToday, 0, "Villager#getRestocksToday"); }

    @Override
    public void setRestocksToday(int restocksToday) { EntityStates.write(furnaceHandle(), M, s -> s.setVillagerRestocksToday(restocksToday), "Villager#setRestocksToday"); }

    @Override
    public boolean sleep(org.bukkit.Location location) {
        Preconditions.checkArgument(location != null, "Location cannot be null");
        Preconditions.checkArgument(location.getWorld() != null, "Location needs to be in a world");
        Preconditions.checkArgument(location.getWorld().equals(getWorld()), "Cannot sleep across worlds");
        int x = location.getBlockX(), y = location.getBlockY(), z = location.getBlockZ();
        return EntityStates.change(furnaceHandle(), M, s -> s.villagerSleep(x, y, z), false, "Villager#sleep");
    }

    @Override
    public void wakeup() {
        Preconditions.checkState(isSleeping(), "Cannot wakeup if not sleeping");
        EntityStates.write(furnaceHandle(), M, MobState::villagerWakeup, "Villager#wakeup");
    }

    @Override
    public void shakeHead() { EntityStates.write(furnaceHandle(), M, MobState::villagerShakeHead, "Villager#shakeHead"); }

    @Override
    public org.bukkit.entity.ZombieVillager zombify() {
        java.util.UUID id = EntityStates.change(furnaceHandle(), M, MobState::villagerZombify, null, "Villager#zombify");
        return id == null ? null : (org.bukkit.entity.ZombieVillager) org.bukkit.Bukkit.getEntity(id);
    }

    private static final com.destroystokyo.paper.entity.villager.ReputationType[] REPUTATION_TYPES = com.destroystokyo.paper.entity.villager.ReputationType.values();

    private static com.destroystokyo.paper.entity.villager.Reputation toReputation(java.util.Map<Integer, Integer> values) {
        java.util.Map<com.destroystokyo.paper.entity.villager.ReputationType, Integer> map = new java.util.EnumMap<>(com.destroystokyo.paper.entity.villager.ReputationType.class);
        values.forEach((k, v) -> map.put(REPUTATION_TYPES[k], v));
        return new com.destroystokyo.paper.entity.villager.Reputation(map);
    }

    @Override
    public com.destroystokyo.paper.entity.villager.Reputation getReputation(java.util.UUID uniqueId) {
        var all = EntityStates.read(furnaceHandle(), M, MobState::villagerReputations, java.util.Map.<java.util.UUID, java.util.Map<Integer, Integer>>of(), "Villager#getReputation");
        var one = all.get(uniqueId);
        return one == null ? new com.destroystokyo.paper.entity.villager.Reputation(new java.util.EnumMap<>(com.destroystokyo.paper.entity.villager.ReputationType.class)) : toReputation(one);
    }

    @Override
    public java.util.Map<java.util.UUID, com.destroystokyo.paper.entity.villager.Reputation> getReputations() {
        var all = EntityStates.read(furnaceHandle(), M, MobState::villagerReputations, java.util.Map.<java.util.UUID, java.util.Map<Integer, Integer>>of(), "Villager#getReputations");
        java.util.Map<java.util.UUID, com.destroystokyo.paper.entity.villager.Reputation> out = new java.util.HashMap<>();
        all.forEach((k, v) -> out.put(k, toReputation(v)));
        return out;
    }

    @Override
    public void setReputation(java.util.UUID uniqueId, com.destroystokyo.paper.entity.villager.Reputation reputation) {
        java.util.Map<Integer, Integer> values = new java.util.TreeMap<>();
        for (var t : REPUTATION_TYPES) if (reputation.hasReputationSet(t)) values.put(t.ordinal(), reputation.getReputation(t));
        EntityStates.write(furnaceHandle(), M, s -> s.setVillagerReputation(uniqueId, values), "Villager#setReputation");
    }

    @Override
    public void setReputations(java.util.Map<java.util.UUID, com.destroystokyo.paper.entity.villager.Reputation> reputations) {
        for (var e : reputations.entrySet()) setReputation(e.getKey(), e.getValue());
    }

    @Override
    public void clearReputations() { EntityStates.write(furnaceHandle(), M, MobState::clearVillagerReputations, "Villager#clearReputations"); }
}

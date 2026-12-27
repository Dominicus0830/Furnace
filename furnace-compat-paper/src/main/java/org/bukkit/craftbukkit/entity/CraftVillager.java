package org.bukkit.craftbukkit.entity;

import com.google.common.base.Preconditions;
import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

public class CraftVillager extends org.bukkit.craftbukkit.entity.CraftAbstractVillager implements org.bukkit.entity.Villager {

    private static final Class<MobState> M = MobState.class;

    public CraftVillager(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftVillager(server, entity)}. */
    public CraftVillager(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.npc.Villager entity) { super(server, entity); }

    public static Profession nmsToBukkitProfession(net.minecraft.world.entity.npc.VillagerProfession nms) {
        return Profession.valueOf(net.minecraft.core.registries.BuiltInRegistries.VILLAGER_PROFESSION.getKey(nms).getPath().toUpperCase(java.util.Locale.ROOT));
    }

    public static net.minecraft.world.entity.npc.VillagerProfession bukkitToNmsProfession(Profession bukkit) {
        return (net.minecraft.world.entity.npc.VillagerProfession) net.minecraft.core.registries.BuiltInRegistries.VILLAGER_PROFESSION
                .get(org.bukkit.craftbukkit.util.CraftNamespacedKey.toMinecraft(bukkit.getKey()));
    }

    @Override
    public Profession getProfession() {
        return org.bukkit.Registry.VILLAGER_PROFESSION.get(key(EntityStates.read(furnaceHandle(), M, MobState::villagerProfession, "minecraft:none", "Villager#getProfession")));
    }

    @Override
    public void setProfession(Profession profession) {
        Preconditions.checkArgument(profession != null, "Profession cannot be null");
        String key = profession.getKey().toString();
        EntityStates.write(furnaceHandle(), M, s -> s.setVillagerProfession(key), "Villager#setProfession");
    }

    @Override
    public Type getVillagerType() {
        return org.bukkit.Registry.VILLAGER_TYPE.get(key(EntityStates.read(furnaceHandle(), M, MobState::villagerType, "minecraft:plains", "Villager#getVillagerType")));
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

package org.bukkit.craftbukkit.block;

import java.util.Collection;
import java.util.UUID;
import java.util.function.Function;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.spawner.TrialSpawnerConfiguration;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.NbtList;
import org.domi.furnace.compat.paper.CompatTrialSpawnerConfiguration;

/**
 * 블록 엔티티 trial_spawner 의 블록 상태(Paper CraftTrialSpawner 이름). 블록 엔티티 NBT 사본 위에서 읽고 쓴다(바닐라 TrialSpawner 코덱: normal_config·
 * ominous_config·required_player_range·target_cooldown_length·registered_players·current_mobs; 빠진 값은 기본값).
 */
public class CraftTrialSpawner extends org.bukkit.craftbukkit.block.CraftBlockEntityState implements org.bukkit.block.TrialSpawner {

    private CompatTrialSpawnerConfiguration normalConfig;
    private CompatTrialSpawnerConfiguration ominousConfig;

    public CraftTrialSpawner(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) {
        super(dimension, pos, data);
    }

    /** 설정 둘은 처음 쓸 때 사본 NBT 에서 읽는다(복사본은 생성 뒤에 NBT 를 싣기 때문). */
    private void init() {
        if (normalConfig != null) return;
        NbtCompound n = snapshotNbt();
        var owner = new CompatTrialSpawnerConfiguration.TrialSpawnerOwner() {
            @Override public int getRequiredPlayerRange() { return CraftTrialSpawner.this.getRequiredPlayerRange(); }

            @Override public void setRequiredPlayerRange(int range) { CraftTrialSpawner.this.setRequiredPlayerRange(range); }

            @Override public NbtCompound root() { return snapshotNbt(); }
        };
        normalConfig = new CompatTrialSpawnerConfiguration(config(n, "normal_config"), owner);
        ominousConfig = new CompatTrialSpawnerConfiguration(config(n, "ominous_config"), owner);
    }

    /** 1.21.2~: 설정은 레지스트리 이름이거나 바로 적은 묶음이다(모르는 이름이면 기본값). 불길한 설정은 일반 설정을 물려받지 않는다. */
    private static NbtCompound config(NbtCompound n, String key) {
        if (!(n.get(key) instanceof String id)) return n.getCompound(key);
        NbtCompound named = org.domi.furnace.compat.CompatInternals.get().trialSpawnerConfig(id);
        return named == null ? new NbtCompound() : named;
    }

    @Override
    protected void applyToSnapshot() {
        super.applyToSnapshot();
        if (normalConfig == null) return;
        NbtCompound n = snapshotNbt();
        n.putCompound("normal_config", normalConfig.write());
        n.putCompound("ominous_config", ominousConfig.write());
    }

    @Override
    public int getCooldownLength() { return snapshotNbt().contains("target_cooldown_length") ? snapshotNbt().getInt("target_cooldown_length") : 36000; }

    @Override
    public void setCooldownLength(int ticks) { snapshotNbt().putInt("target_cooldown_length", ticks); }

    @Override
    public int getRequiredPlayerRange() { return snapshotNbt().contains("required_player_range") ? snapshotNbt().getInt("required_player_range") : 14; }

    @Override
    public void setRequiredPlayerRange(int range) { snapshotNbt().putInt("required_player_range", range); }

    // ---- 추적 중인 플레이어(registered_players)·엔티티(current_mobs): UUID int[4] 목록

    private java.util.Set<UUID> ids(String key) {
        java.util.Set<UUID> out = new java.util.LinkedHashSet<>();
        NbtList l = snapshotNbt().getList(key);
        for (int i = 0; i < l.size(); i++) {
            int[] a = l.getIntArray(i);
            if (a.length == 4) out.add(new UUID((long) a[0] << 32 | a[1] & 0xFFFFFFFFL, (long) a[2] << 32 | a[3] & 0xFFFFFFFFL));
        }
        return out;
    }

    private void putIds(String key, java.util.Set<UUID> set) {
        NbtList l = new NbtList();
        for (UUID u : set) {
            long m = u.getMostSignificantBits(), lo = u.getLeastSignificantBits();
            l.add(new int[]{(int) (m >> 32), (int) m, (int) (lo >> 32), (int) lo});
        }
        snapshotNbt().putList(key, l);
    }

    private <T> Collection<T> resolve(String key, Function<UUID, T> lookup) {
        var out = com.google.common.collect.ImmutableSet.<T>builder();
        for (UUID u : ids(key)) {
            T t = lookup.apply(u);
            if (t != null) out.add(t);
        }
        return out.build();
    }

    @Override
    public Collection<Player> getTrackedPlayers() { return resolve("registered_players", Bukkit::getPlayer); }

    @Override
    public boolean isTrackingPlayer(Player player) {
        com.google.common.base.Preconditions.checkArgument(player != null, "Player cannot be null");
        return ids("registered_players").contains(player.getUniqueId());
    }

    @Override
    public void startTrackingPlayer(Player player) {
        com.google.common.base.Preconditions.checkArgument(player != null, "Player cannot be null");
        var s = ids("registered_players");
        s.add(player.getUniqueId());
        putIds("registered_players", s);
    }

    @Override
    public void stopTrackingPlayer(Player player) {
        com.google.common.base.Preconditions.checkArgument(player != null, "Player cannot be null");
        var s = ids("registered_players");
        s.remove(player.getUniqueId());
        putIds("registered_players", s);
    }

    @Override
    public Collection<Entity> getTrackedEntities() { return resolve("current_mobs", Bukkit::getEntity); }

    @Override
    public boolean isTrackingEntity(Entity entity) {
        com.google.common.base.Preconditions.checkArgument(entity != null, "Entity cannot be null");
        return ids("current_mobs").contains(entity.getUniqueId());
    }

    @Override
    public void startTrackingEntity(Entity entity) {
        com.google.common.base.Preconditions.checkArgument(entity != null, "Entity cannot be null");
        var s = ids("current_mobs");
        s.add(entity.getUniqueId());
        putIds("current_mobs", s);
    }

    @Override
    public void stopTrackingEntity(Entity entity) {
        com.google.common.base.Preconditions.checkArgument(entity != null, "Entity cannot be null");
        var s = ids("current_mobs");
        s.remove(entity.getUniqueId());
        putIds("current_mobs", s);
    }

    // ---- 불길한 상태는 블록 상태의 ominous 값

    @Override
    public boolean isOminous() { return getBlockData().getAsString().contains("ominous=true"); }

    @Override
    public void setOminous(boolean ominous) {
        String s = getBlockData().getAsString().replace("ominous=" + !ominous, "ominous=" + ominous);
        setBlockData(Bukkit.createBlockData(s));
    }

    @Override
    public TrialSpawnerConfiguration getNormalConfiguration() {
        init();
        return normalConfig;
    }

    @Override
    public TrialSpawnerConfiguration getOminousConfiguration() {
        init();
        return ominousConfig;
    }

    // ---- 1.21.4: 다음 시각(게임 시각) — 저장 키 cooldown_ends_at·next_mob_spawns_at

    @Override
    public long getCooldownEnd() { return snapshotNbt().contains("cooldown_ends_at") ? snapshotNbt().getLong("cooldown_ends_at") : 0L; }

    @Override
    public void setCooldownEnd(long ticks) { snapshotNbt().putLong("cooldown_ends_at", ticks); }

    @Override
    public long getNextSpawnAttempt() { return snapshotNbt().contains("next_mob_spawns_at") ? snapshotNbt().getLong("next_mob_spawns_at") : 0L; }

    @Override
    public void setNextSpawnAttempt(long ticks) { snapshotNbt().putLong("next_mob_spawns_at", ticks); }
}

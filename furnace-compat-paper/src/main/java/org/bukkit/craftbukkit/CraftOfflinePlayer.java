package org.bukkit.craftbukkit;

import java.util.UUID;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.domi.furnace.compat.paper.Compat;

/**
 * 접속 중이 아닐 수 있는 플레이어(CraftBukkit CraftOfflinePlayer 와 같은 이름). UUID 와, 알면 이름을 든다.
 * 같음은 UUID 로 가른다(CraftBukkit 처럼 — 접속 중 Player 와도 UUID 가 같으면 같은 플레이어로 본다).
 */
@org.bukkit.configuration.serialization.SerializableAs("Player")
public final class CraftOfflinePlayer implements OfflinePlayer {

    private final UUID id;
    /** 만들 때 알려진 이름(모르면 null — 그때는 서버 기록에서 찾는다). */
    private final String knownName;

    CraftOfflinePlayer(UUID id, String knownName) {
        this.id = id;
        this.knownName = knownName;
    }

    /** Paper CraftOfflinePlayer(server, profile) 생성자. */
    protected CraftOfflinePlayer(CraftServer server, com.mojang.authlib.GameProfile profile) { this(profile.getId(), profile.getName()); }

    public org.bukkit.Server getServer() { return CraftServer.INSTANCE; }

    // ---- 메타데이터(Paper 와 같은 플레이어 메타데이터 저장소)

    public void setMetadata(String key, org.bukkit.metadata.MetadataValue value) { Compat.playerMetadata().setMetadata(this, key, value); }

    public java.util.List<org.bukkit.metadata.MetadataValue> getMetadata(String key) { return Compat.playerMetadata().getMetadata(this, key); }

    public boolean hasMetadata(String key) { return Compat.playerMetadata().hasMetadata(this, key); }

    public void removeMetadata(String key, org.bukkit.plugin.Plugin plugin) { Compat.playerMetadata().removeMetadata(this, key, plugin); }

    public void setBanned(boolean banned) {
        if (banned) profileBans().addBan(getPlayerProfile(), (String) null, (java.util.Date) null, (String) null);
        else profileBans().pardon(getPlayerProfile());
    }

    // ---- 저장 파일(Paper 의 비공개 메서드 — 반사로 부르는 플러그인용)

    private net.minecraft.nbt.CompoundTag getData() { return org.domi.furnace.compat.nms.NmsPlayerFiles.read(id.toString()); }

    private net.minecraft.nbt.CompoundTag getBukkitData() { return child(getData(), "bukkit"); }

    private net.minecraft.nbt.CompoundTag getPaperData() { return child(getData(), "Paper"); }

    private static net.minecraft.nbt.CompoundTag child(net.minecraft.nbt.CompoundTag data, String key) {
        if (data == null) return null;
        if (!data.contains(key)) data.put(key, new net.minecraft.nbt.CompoundTag());
        return data.getCompoundOrEmpty(key);
    }

    private java.io.File getDataFile() {
        return new java.io.File(new java.io.File(org.bukkit.Bukkit.getWorlds().get(0).getWorldFolder(), "playerdata"), id + ".dat");
    }

    private net.minecraft.stats.ServerStatsCounter getStatisticManager() { return org.domi.furnace.compat.nms.NmsServerFields.playerStats(id); }

    private org.domi.furnace.api.entity.OfflinePlayer furnace() { return Compat.furnace().offlinePlayer(id); }

    @Override
    public boolean isOnline() { return getPlayer() != null; }

    /** Paper: 접속 중이면 접속 때 받은 속성까지, 아니면 이름(서버가 아는 것)과 UUID. */
    @Override
    public com.destroystokyo.paper.profile.PlayerProfile getPlayerProfile() {
        var online = Compat.furnace().player(id);
        if (online != null) {
            com.destroystokyo.paper.profile.PlayerProfile profile = new com.destroystokyo.paper.profile.CraftPlayerProfile(id, online.name());
            for (var p : online.profileProperties()) profile.setProperty(new com.destroystokyo.paper.profile.ProfileProperty(p.name(), p.value(), p.signature()));
            return profile;
        }
        return new com.destroystokyo.paper.profile.CraftPlayerProfile(id, getName());
    }

    /** CraftBukkit 처럼: 접속 중이면 지금 이름, 아니면 만들 때 받은 이름, 그것도 없으면 서버 기록(usercache·저장 데이터)의 이름, 없으면 null. */
    @Override
    public String getName() {
        Player p = getPlayer();
        if (p != null) return p.getName();
        if (knownName != null) return knownName;
        return furnace().name();
    }

    @Override
    public UUID getUniqueId() { return id; }

    // ---- 접속 기록(Paper CraftOfflinePlayer — 접속 중이면 Player 값, 아니면 저장 파일. hasPlayedBefore·isConnected 는 접속과 무관)

    @Override
    public boolean isConnected() { return false; }

    @Override
    @Deprecated
    public org.bukkit.Location getBedSpawnLocation() { return getRespawnLocation(); }

    /** Paper: 저장 파일의 SpawnX·Y·Z(모두 있어야), 월드는 SpawnDimension 의 월드(없으면 옛 SpawnWorld 이름), yaw 는 SpawnAngle. */
    @Override
    public org.bukkit.Location getRespawnLocation() {
        var s = furnace().savedRespawnNow();
        if (s == null) return null;
        org.bukkit.World w = s.worldName() == null ? null : org.bukkit.Bukkit.getWorld(s.worldName());
        if (s.dimension() != null) {
            org.bukkit.World d = Compat.world(s.dimension());
            if (d != null) w = d;
        }
        return w == null ? null : new org.bukkit.Location(w, s.x(), s.y(), s.z(), s.angle(), 0.0F);
    }

    @Override
    public boolean hasPlayedBefore() { return furnace().playHistoryNow().saved(); }

    @Override
    public long getFirstPlayed() {
        Player p = getPlayer();
        return p != null ? p.getFirstPlayed() : furnace().playHistoryNow().firstPlayed();
    }

    @Override
    public long getLastPlayed() {
        Player p = getPlayer();
        return p != null ? p.getLastPlayed() : furnace().playHistoryNow().lastPlayed();
    }

    @Override
    public long getLastLogin() {
        Player p = getPlayer();
        return p != null ? p.getLastLogin() : furnace().playHistoryNow().lastLogin();
    }

    @Override
    public long getLastSeen() {
        Player p = getPlayer();
        return p != null ? p.getLastSeen() : furnace().playHistoryNow().lastSeen();
    }

    @Override
    public Player getPlayer() { return Compat.player(Compat.furnace().player(id)); }

    // ---- 밴·화이트리스트(Paper CraftOfflinePlayer — 프로필 밴 목록·whitelist.json)

    private org.bukkit.ban.ProfileBanList profileBans() { return org.bukkit.craftbukkit.CraftServer.INSTANCE.getBanList(org.bukkit.BanList.Type.PROFILE); }

    @Override
    public boolean isBanned() { return profileBans().isBanned(getPlayerProfile()); }

    @Override
    @SuppressWarnings("unchecked")
    public <E extends org.bukkit.BanEntry<? super com.destroystokyo.paper.profile.PlayerProfile>> E ban(String reason, java.util.Date expires, String source) {
        return (E) profileBans().addBan(getPlayerProfile(), reason, expires, source);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <E extends org.bukkit.BanEntry<? super com.destroystokyo.paper.profile.PlayerProfile>> E ban(String reason, java.time.Instant expires, String source) {
        return (E) profileBans().addBan(getPlayerProfile(), reason, expires, source);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <E extends org.bukkit.BanEntry<? super com.destroystokyo.paper.profile.PlayerProfile>> E ban(String reason, java.time.Duration duration, String source) {
        return (E) profileBans().addBan(getPlayerProfile(), reason, duration, source);
    }

    @Override
    public boolean isWhitelisted() { return furnace().isWhitelisted(); }

    @Override
    public void setWhitelisted(boolean value) { furnace().setWhitelisted(value); }

    // ---- 저장 파일의 위치(Paper CraftOfflinePlayer#getLocation·getLastDeathLocation)

    private static org.bukkit.Location at(org.domi.furnace.api.entity.OfflinePlayer.SavedLocation s) {
        if (s == null) return null;
        return new org.bukkit.Location(Compat.world(s.dimension()), s.x(), s.y(), s.z(), s.yaw(), s.pitch());
    }

    @Override
    public org.bukkit.Location getLocation() { return at(furnace().savedLocationNow()); }

    @Override
    public org.bukkit.Location getLastDeathLocation() { return at(furnace().savedLastDeathLocationNow()); }

    @Override
    public boolean isOp() { return furnace().isOp(); }

    /** CraftBukkit 처럼 값이 같으면 아무것도 안 한다. 이름을 모르는 플레이어를 OP 로 만들면 IllegalStateException(Furnace 규칙). */
    @Override
    public void setOp(boolean value) {
        if (value == isOp()) return;
        furnace().setOpLevel(value ? 4 : 0);
    }

    private final io.papermc.paper.persistence.PersistentDataContainerView pdcView = org.domi.furnace.compat.paper.PdcViews.live(() -> furnace().persistentDataNow());

    @Override
    public io.papermc.paper.persistence.PersistentDataContainerView getPersistentDataContainer() { return pdcView; }

    /** 설정에 쓸 값: {@code UUID} 하나(Paper 와 같다). */
    @Override
    public java.util.Map<String, Object> serialize() {
        java.util.Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("UUID", id.toString());
        return result;
    }

    /** 옛 형식({@code name} 키)이 있으면 이름으로, 아니면 {@code UUID} 로 찾는다 — Paper 와 같다. */
    public static OfflinePlayer deserialize(java.util.Map<String, Object> args) {
        if (args.get("name") != null) return org.bukkit.Bukkit.getServer().getOfflinePlayer((String) args.get("name"));
        return org.bukkit.Bukkit.getServer().getOfflinePlayer(UUID.fromString((String) args.get("UUID")));
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof OfflinePlayer other && other.getUniqueId() != null && id.equals(other.getUniqueId());
    }

    @Override
    public int hashCode() { return 97 * 5 + id.hashCode(); }

    @Override
    public String toString() { return "CraftOfflinePlayer[UUID=" + id + "]"; }

    // ---- 통계(Paper CraftStatistic 과 같은 검사·문구, 서버 통계 다리)

    @Override
    public void incrementStatistic(org.bukkit.Statistic statistic) { org.domi.furnace.compat.paper.BukkitStatistics.increment(getUniqueId(), statistic, 1); }

    @Override
    public void decrementStatistic(org.bukkit.Statistic statistic) { org.domi.furnace.compat.paper.BukkitStatistics.decrement(getUniqueId(), statistic, 1); }

    @Override
    public void incrementStatistic(org.bukkit.Statistic statistic, int amount) { org.domi.furnace.compat.paper.BukkitStatistics.increment(getUniqueId(), statistic, amount); }

    @Override
    public void decrementStatistic(org.bukkit.Statistic statistic, int amount) { org.domi.furnace.compat.paper.BukkitStatistics.decrement(getUniqueId(), statistic, amount); }

    @Override
    public void setStatistic(org.bukkit.Statistic statistic, int newValue) { org.domi.furnace.compat.paper.BukkitStatistics.set(getUniqueId(), statistic, newValue); }

    @Override
    public int getStatistic(org.bukkit.Statistic statistic) { return org.domi.furnace.compat.paper.BukkitStatistics.get(getUniqueId(), statistic); }

    @Override
    public void incrementStatistic(org.bukkit.Statistic statistic, org.bukkit.Material material) { org.domi.furnace.compat.paper.BukkitStatistics.increment(getUniqueId(), statistic, material, 1); }

    @Override
    public void decrementStatistic(org.bukkit.Statistic statistic, org.bukkit.Material material) { org.domi.furnace.compat.paper.BukkitStatistics.decrement(getUniqueId(), statistic, material, 1); }

    @Override
    public int getStatistic(org.bukkit.Statistic statistic, org.bukkit.Material material) { return org.domi.furnace.compat.paper.BukkitStatistics.get(getUniqueId(), statistic, material); }

    @Override
    public void incrementStatistic(org.bukkit.Statistic statistic, org.bukkit.Material material, int amount) { org.domi.furnace.compat.paper.BukkitStatistics.increment(getUniqueId(), statistic, material, amount); }

    @Override
    public void decrementStatistic(org.bukkit.Statistic statistic, org.bukkit.Material material, int amount) { org.domi.furnace.compat.paper.BukkitStatistics.decrement(getUniqueId(), statistic, material, amount); }

    @Override
    public void setStatistic(org.bukkit.Statistic statistic, org.bukkit.Material material, int newValue) { org.domi.furnace.compat.paper.BukkitStatistics.set(getUniqueId(), statistic, material, newValue); }

    @Override
    public void incrementStatistic(org.bukkit.Statistic statistic, org.bukkit.entity.EntityType entityType) { org.domi.furnace.compat.paper.BukkitStatistics.increment(getUniqueId(), statistic, entityType, 1); }

    @Override
    public void decrementStatistic(org.bukkit.Statistic statistic, org.bukkit.entity.EntityType entityType) { org.domi.furnace.compat.paper.BukkitStatistics.decrement(getUniqueId(), statistic, entityType, 1); }

    @Override
    public int getStatistic(org.bukkit.Statistic statistic, org.bukkit.entity.EntityType entityType) { return org.domi.furnace.compat.paper.BukkitStatistics.get(getUniqueId(), statistic, entityType); }

    @Override
    public void incrementStatistic(org.bukkit.Statistic statistic, org.bukkit.entity.EntityType entityType, int amount) { org.domi.furnace.compat.paper.BukkitStatistics.increment(getUniqueId(), statistic, entityType, amount); }

    @Override
    public void decrementStatistic(org.bukkit.Statistic statistic, org.bukkit.entity.EntityType entityType, int amount) { org.domi.furnace.compat.paper.BukkitStatistics.decrement(getUniqueId(), statistic, entityType, amount); }

    @Override
    public void setStatistic(org.bukkit.Statistic statistic, org.bukkit.entity.EntityType entityType, int newValue) { org.domi.furnace.compat.paper.BukkitStatistics.set(getUniqueId(), statistic, entityType, newValue); }
}

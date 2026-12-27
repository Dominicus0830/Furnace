package org.bukkit.craftbukkit.ban;

import com.destroystokyo.paper.profile.PlayerProfile;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.bukkit.BanEntry;
import org.bukkit.ban.ProfileBanList;
import org.domi.furnace.api.access.AccessLists;
import org.domi.furnace.compat.paper.Compat;

/** Paper CraftProfileBanList: 플레이어 밴 목록. 목록만 고치고 접속 중인 사람은 내보내지 않는다(Bukkit 규칙). */
public class CraftProfileBanList implements ProfileBanList {

    private static AccessLists access() { return Compat.furnace().access(); }

    private static String blankToNull(String s) { return s == null || s.isBlank() ? null : s; }

    /** 문자열 대상(UUID 또는 이름) → 서버가 아는 프로필, 모르면 null(Spigot 은 프로필 캐시에서 찾는다). */
    private static PlayerProfile lookup(String target) {
        com.google.common.base.Preconditions.checkArgument(target != null, "Target cannot be null");
        UUID uuid = null;
        try {
            uuid = UUID.fromString(target);
        } catch (IllegalArgumentException ignored) {
            // 이름이다
        }
        if (uuid != null) {
            var p = Compat.furnace().offlinePlayer(uuid);
            return p == null ? null : org.bukkit.craftbukkit.CraftServer.INSTANCE.createProfile(uuid, p.name());
        }
        var known = Compat.furnace().offlinePlayerCached(target);
        return known == null ? null : org.bukkit.craftbukkit.CraftServer.INSTANCE.createProfile(known.uniqueId(), known.name());
    }

    private static PlayerProfile paper(org.bukkit.profile.PlayerProfile target) {
        com.google.common.base.Preconditions.checkArgument(target != null, "Target cannot be null");
        return org.bukkit.craftbukkit.CraftServer.INSTANCE.createProfile(target.getUniqueId(), target.getName());
    }

    private static UUID idOf(PlayerProfile target) {
        com.google.common.base.Preconditions.checkArgument(target != null, "Target cannot be null");
        com.google.common.base.Preconditions.checkArgument(target.getId() != null, "The PlayerProfile must contain an non null UUID");
        return target.getId();
    }

    // ---- Paper 의 GameProfile·SharedPlayerProfile 겹침(반사·NMS 로 부르는 플러그인용)

    private PlayerProfile fromGameProfile(com.mojang.authlib.GameProfile profile) {
        com.google.common.base.Preconditions.checkArgument(profile != null, "Target cannot be null");
        return org.bukkit.craftbukkit.CraftServer.INSTANCE.createProfile(profile.getId(), profile.getName());
    }

    public BanEntry<PlayerProfile> getBanEntry(com.mojang.authlib.GameProfile target) { return getBanEntry(fromGameProfile(target)); }

    public BanEntry<PlayerProfile> addBan(com.mojang.authlib.GameProfile target, String reason, Date expires, String source) {
        return addBan(fromGameProfile(target), reason, expires, source);
    }

    private boolean isBanned(com.mojang.authlib.GameProfile target) { return isBanned(fromGameProfile(target)); }

    private void pardon(com.mojang.authlib.GameProfile target) { pardon(fromGameProfile(target)); }

    private boolean isBanned(com.destroystokyo.paper.profile.SharedPlayerProfile target) {
        com.google.common.base.Preconditions.checkArgument(target != null, "Target cannot be null");
        return isBanned(org.bukkit.craftbukkit.CraftServer.INSTANCE.createProfile(target.getUniqueId(), target.getName()));
    }

    private void pardon(com.destroystokyo.paper.profile.SharedPlayerProfile target) {
        com.google.common.base.Preconditions.checkArgument(target != null, "Target cannot be null");
        pardon(org.bukkit.craftbukkit.CraftServer.INSTANCE.createProfile(target.getUniqueId(), target.getName()));
    }

    @Override
    public BanEntry<PlayerProfile> getBanEntry(PlayerProfile target) {
        UUID id = idOf(target);
        var e = access().playerBan(id);
        return e == null ? null : new CraftProfileBanEntry(id, e.name() != null ? e.name() : target.getName(), e);
    }

    @Override
    public BanEntry<PlayerProfile> getBanEntry(String target) {
        PlayerProfile p = lookup(target);
        return p == null ? null : getBanEntry(p);
    }

    @Override
    @Deprecated
    @SuppressWarnings("unchecked")
    public <E extends BanEntry<? super PlayerProfile>> E getBanEntry(org.bukkit.profile.PlayerProfile target) {
        return (E) getBanEntry(paper(target));
    }

    @Override
    public BanEntry<PlayerProfile> addBan(PlayerProfile target, String reason, Date expires, String source) {
        UUID id = idOf(target);
        access().addPlayerBan(id, target.getName(), blankToNull(reason), expires != null ? expires.toInstant() : null, blankToNull(source), null);
        return getBanEntry(target);
    }

    @Override
    public BanEntry<PlayerProfile> addBan(PlayerProfile target, String reason, Instant expires, String source) {
        return addBan(target, reason, expires != null ? Date.from(expires) : null, source);
    }

    @Override
    public BanEntry<PlayerProfile> addBan(PlayerProfile target, String reason, Duration duration, String source) {
        return addBan(target, reason, duration != null ? Date.from(Instant.now().plus(duration)) : null, source);
    }

    @Override
    public BanEntry<PlayerProfile> addBan(String target, String reason, Date expires, String source) {
        PlayerProfile p = lookup(target);
        return p == null ? null : addBan(p, reason, expires, source);
    }

    @Override
    @Deprecated
    @SuppressWarnings("unchecked")
    public <E extends BanEntry<? super PlayerProfile>> E addBan(org.bukkit.profile.PlayerProfile target, String reason, Date expires, String source) {
        return (E) addBan(paper(target), reason, expires, source);
    }

    @Override
    @Deprecated
    @SuppressWarnings("unchecked")
    public <E extends BanEntry<? super PlayerProfile>> E addBan(org.bukkit.profile.PlayerProfile target, String reason, Instant expires, String source) {
        return (E) addBan(paper(target), reason, expires, source);
    }

    @Override
    @Deprecated
    @SuppressWarnings("unchecked")
    public <E extends BanEntry<? super PlayerProfile>> E addBan(org.bukkit.profile.PlayerProfile target, String reason, Duration duration, String source) {
        return (E) addBan(paper(target), reason, duration, source);
    }

    @Override
    public Set<BanEntry> getBanEntries() {
        Set<BanEntry> out = new HashSet<>();
        for (var e : access().bannedPlayers()) out.add(new CraftProfileBanEntry(e.uniqueId(), e.name(), e));
        return out;
    }

    @Override
    public Set<BanEntry<PlayerProfile>> getEntries() {
        Set<BanEntry<PlayerProfile>> out = new HashSet<>();
        for (var e : access().bannedPlayers()) out.add(new CraftProfileBanEntry(e.uniqueId(), e.name(), e));
        return out;
    }

    @Override
    public boolean isBanned(PlayerProfile target) { return access().playerBan(idOf(target)) != null; }

    @Override
    public boolean isBanned(String target) {
        PlayerProfile p = lookup(target);
        return p != null && isBanned(p);
    }

    @Override
    @Deprecated
    public boolean isBanned(org.bukkit.profile.PlayerProfile target) { return isBanned(paper(target)); }

    @Override
    public void pardon(PlayerProfile target) { access().removePlayerBan(idOf(target)); }

    @Override
    public void pardon(String target) {
        PlayerProfile p = lookup(target);
        if (p != null) pardon(p);
    }

    @Override
    @Deprecated
    public void pardon(org.bukkit.profile.PlayerProfile target) { pardon(paper(target)); }
}

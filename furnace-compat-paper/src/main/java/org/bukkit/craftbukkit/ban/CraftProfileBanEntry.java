package org.bukkit.craftbukkit.ban;

import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import org.bukkit.BanEntry;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.compat.paper.Compat;

/** Paper CraftProfileBanEntry: 밴 목록(banned-players.json) 한 줄의 편집용 사본. save() 가 만든 때를 지켜 다시 쓴다. */
public final class CraftProfileBanEntry implements BanEntry<com.destroystokyo.paper.profile.PlayerProfile> {

    /** Paper minorDate. */
    private static final long NEVER = java.time.Instant.parse("1899-12-31T04:00:00Z").toEpochMilli();

    private final UUID id;
    private final String name;
    /** 플러그인이 건넨 NMS 목록(Paper 생성자). 서버 목록이면 null. */
    private final net.minecraft.server.players.UserBanList list;
    private final net.minecraft.server.players.NameAndId profile;
    private Date created;
    private String source;
    private Date expiration;
    private String reason;

    CraftProfileBanEntry(UUID id, String name, org.domi.furnace.api.access.BanEntry entry) {
        this.id = id;
        this.name = name;
        this.created = entry.created() != null ? Date.from(entry.created()) : new Date();
        this.source = entry.source();
        this.expiration = entry.expires() != null ? Date.from(entry.expires()) : null;
        this.reason = entry.reason();
        this.list = null;
        this.profile = null;
    }

    /** Paper 생성자: 그 목록의 항목 하나를 편집용으로 베낀다. */
    public CraftProfileBanEntry(net.minecraft.server.players.NameAndId profile, net.minecraft.server.players.UserBanListEntry entry, net.minecraft.server.players.UserBanList list) {
        this.id = profile.id();
        this.name = profile.name();
        this.profile = profile;
        this.list = list;
        this.created = entry.getCreated() != null ? new Date(entry.getCreated().getTime()) : null;
        this.source = entry.getSource();
        this.expiration = entry.getExpires() != null ? new Date(entry.getExpires().getTime()) : null;
        this.reason = entry.getReason();
    }

    @Override
    public String getTarget() { return name; }

    @Override
    public com.destroystokyo.paper.profile.PlayerProfile getBanTarget() { return profile != null ? new com.destroystokyo.paper.profile.CraftPlayerProfile(profile) : CraftServer.INSTANCE.createProfile(id, name); }

    @Override
    public Date getCreated() { return created == null ? null : (Date) created.clone(); }

    @Override
    public void setCreated(Date created) { this.created = created; }

    @Override
    public String getSource() { return source; }

    @Override
    public void setSource(String source) { this.source = source; }

    @Override
    public Date getExpiration() { return expiration == null ? null : (Date) expiration.clone(); }

    @Override
    public void setExpiration(Date expiration) {
        this.expiration = expiration != null && expiration.getTime() == NEVER ? null : expiration;   // Paper: 이 날짜는 "끝나지 않음"
    }

    @Override
    public String getReason() { return reason; }

    @Override
    public void setReason(String reason) { this.reason = reason; }

    @Override
    public void save() {
        if (list != null) {
            list.add(new net.minecraft.server.players.UserBanListEntry(profile, created, source, expiration, reason));
            return;
        }
        Compat.furnace().access().addPlayerBan(id, name, reason, expiration != null ? expiration.toInstant() : null, source,
                created != null ? created.toInstant() : null);
    }

    @Override
    public void remove() {
        if (list != null) list.remove(profile);
        else Compat.furnace().access().removePlayerBan(id);
    }
}

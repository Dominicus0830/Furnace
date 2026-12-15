package org.bukkit.craftbukkit.ban;

import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import org.bukkit.BanEntry;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.compat.paper.Compat;

/** Paper CraftProfileBanEntry: 밴 목록(banned-players.json) 한 줄의 편집용 사본. save() 가 만든 때를 지켜 다시 쓴다. */
public final class CraftProfileBanEntry implements BanEntry<com.destroystokyo.paper.profile.PlayerProfile> {

    private final UUID id;
    private final String name;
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
    }

    @Override
    public String getTarget() { return name; }

    @Override
    public com.destroystokyo.paper.profile.PlayerProfile getBanTarget() { return CraftServer.INSTANCE.createProfile(id, name); }

    @Override
    public Date getCreated() { return created; }

    @Override
    public void setCreated(Date created) { this.created = created; }

    @Override
    public String getSource() { return source; }

    @Override
    public void setSource(String source) { this.source = source; }

    @Override
    public Date getExpiration() { return expiration; }

    @Override
    public void setExpiration(Date expiration) { this.expiration = expiration; }

    @Override
    public String getReason() { return reason; }

    @Override
    public void setReason(String reason) { this.reason = reason; }

    @Override
    public void save() {
        Compat.furnace().access().addPlayerBan(id, name, reason, expiration != null ? expiration.toInstant() : null, source,
                created != null ? created.toInstant() : null);
    }

    @Override
    public void remove() { Compat.furnace().access().removePlayerBan(id); }
}

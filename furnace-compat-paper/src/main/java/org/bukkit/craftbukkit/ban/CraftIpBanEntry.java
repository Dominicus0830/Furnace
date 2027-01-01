package org.bukkit.craftbukkit.ban;

import java.net.InetAddress;
import java.util.Date;
import org.bukkit.BanEntry;
import org.domi.furnace.compat.paper.Compat;

/** Paper CraftIpBanEntry: IP 밴 목록(banned-ips.json) 한 줄의 편집용 사본. */
public final class CraftIpBanEntry implements BanEntry<InetAddress> {

    /** Paper minorDate. */
    private static final long NEVER = java.time.Instant.parse("1899-12-31T04:00:00Z").toEpochMilli();

    private final String target;
    /** 플러그인이 건넨 NMS 목록(Paper 생성자). 서버 목록이면 null. */
    private final net.minecraft.server.players.IpBanList list;
    private Date created;
    private String source;
    private Date expiration;
    private String reason;

    CraftIpBanEntry(String target, org.domi.furnace.api.access.IpBanEntry entry) {
        this.target = target;
        this.created = entry.created() != null ? Date.from(entry.created()) : new Date();
        this.source = entry.source();
        this.expiration = entry.expires() != null ? Date.from(entry.expires()) : null;
        this.reason = entry.reason();
        this.list = null;
    }

    /** Paper 생성자: 그 목록의 항목 하나를 편집용으로 베낀다. */
    public CraftIpBanEntry(String target, net.minecraft.server.players.IpBanListEntry entry, net.minecraft.server.players.IpBanList list) {
        this.target = target;
        this.list = list;
        this.created = entry.getCreated() != null ? new Date(entry.getCreated().getTime()) : null;
        this.source = entry.getSource();
        this.expiration = entry.getExpires() != null ? new Date(entry.getExpires().getTime()) : null;
        this.reason = entry.getReason();
    }

    @Override
    public String getTarget() { return target; }

    @Override
    public InetAddress getBanTarget() {
        try {
            return InetAddress.getByName(target);
        } catch (java.net.UnknownHostException e) {
            throw new IllegalStateException("not an IP address: " + target, e);
        }
    }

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
            list.add(new net.minecraft.server.players.IpBanListEntry(target, created, source, expiration, reason));
            return;
        }
        Compat.furnace().access().addIpBan(target, reason, expiration != null ? expiration.toInstant() : null, source,
                created != null ? created.toInstant() : null);
    }

    @Override
    public void remove() {
        if (list != null) list.remove(target);
        else Compat.furnace().access().unbanIp(target);
    }
}

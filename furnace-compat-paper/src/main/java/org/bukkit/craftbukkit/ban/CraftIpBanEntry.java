package org.bukkit.craftbukkit.ban;

import java.net.InetAddress;
import java.util.Date;
import org.bukkit.BanEntry;
import org.domi.furnace.compat.paper.Compat;

/** Paper CraftIpBanEntry: IP 밴 목록(banned-ips.json) 한 줄의 편집용 사본. */
public final class CraftIpBanEntry implements BanEntry<InetAddress> {

    private final String target;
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
        Compat.furnace().access().addIpBan(target, reason, expiration != null ? expiration.toInstant() : null, source,
                created != null ? created.toInstant() : null);
    }

    @Override
    public void remove() { Compat.furnace().access().unbanIp(target); }
}

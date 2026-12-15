package org.bukkit.craftbukkit.ban;

import java.net.InetAddress;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.HashSet;
import java.util.Set;
import org.bukkit.BanEntry;
import org.bukkit.ban.IpBanList;
import org.domi.furnace.api.access.AccessLists;
import org.domi.furnace.compat.paper.Compat;

/** Paper CraftIpBanList: IP 밴 목록. 목록만 고치고 접속 중인 사람은 내보내지 않는다(Bukkit 규칙). */
public class CraftIpBanList implements IpBanList {

    private static AccessLists access() { return Compat.furnace().access(); }

    private static String blankToNull(String s) { return s == null || s.isBlank() ? null : s; }

    private static org.domi.furnace.api.access.IpBanEntry find(String ip) {
        for (var e : access().bannedIps()) if (e.ip().equals(ip)) return e;
        return null;
    }

    @Override
    public BanEntry<InetAddress> getBanEntry(InetAddress target) {
        com.google.common.base.Preconditions.checkArgument(target != null, "Target cannot be null");
        return getBanEntry(target.getHostAddress());
    }

    @Override
    public BanEntry<InetAddress> getBanEntry(String target) {
        com.google.common.base.Preconditions.checkArgument(target != null, "Target cannot be null");
        var e = find(target);
        return e == null ? null : new CraftIpBanEntry(target, e);
    }

    @Override
    public BanEntry<InetAddress> addBan(InetAddress target, String reason, Date expires, String source) {
        com.google.common.base.Preconditions.checkArgument(target != null, "Ban target cannot be null");
        return addBan(target.getHostAddress(), reason, expires, source);
    }

    @Override
    public BanEntry<InetAddress> addBan(InetAddress target, String reason, Instant expires, String source) {
        return addBan(target, reason, expires != null ? Date.from(expires) : null, source);
    }

    @Override
    public BanEntry<InetAddress> addBan(InetAddress target, String reason, Duration duration, String source) {
        return addBan(target, reason, duration != null ? Date.from(Instant.now().plus(duration)) : null, source);
    }

    @Override
    public BanEntry<InetAddress> addBan(String target, String reason, Date expires, String source) {
        com.google.common.base.Preconditions.checkArgument(target != null, "Ban target cannot be null");
        access().addIpBan(target, blankToNull(reason), expires != null ? expires.toInstant() : null, blankToNull(source), null);
        return getBanEntry(target);
    }

    @Override
    public Set<BanEntry> getBanEntries() {
        Set<BanEntry> out = new HashSet<>();
        for (var e : access().bannedIps()) out.add(new CraftIpBanEntry(e.ip(), e));
        return out;
    }

    @Override
    public Set<BanEntry<InetAddress>> getEntries() {
        Set<BanEntry<InetAddress>> out = new HashSet<>();
        for (var e : access().bannedIps()) out.add(new CraftIpBanEntry(e.ip(), e));
        return out;
    }

    @Override
    public boolean isBanned(InetAddress target) {
        com.google.common.base.Preconditions.checkArgument(target != null, "Target cannot be null");
        return isBanned(target.getHostAddress());
    }

    @Override
    public boolean isBanned(String target) {
        com.google.common.base.Preconditions.checkArgument(target != null, "Target cannot be null");
        return access().isIpBanned(target);
    }

    @Override
    public void pardon(InetAddress target) {
        com.google.common.base.Preconditions.checkArgument(target != null, "Target cannot be null");
        pardon(target.getHostAddress());
    }

    @Override
    public void pardon(String target) {
        com.google.common.base.Preconditions.checkArgument(target != null, "Target cannot be null");
        access().unbanIp(target);
    }
}

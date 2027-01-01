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

    /** 플러그인이 건넨 NMS 목록(Paper 생성자). 서버 목록이면 null. */
    private final net.minecraft.server.players.IpBanList list;

    public CraftIpBanList() { this.list = null; }

    /** Paper 생성자: 그 목록을 그대로 감싼다. */
    public CraftIpBanList(net.minecraft.server.players.IpBanList list) { this.list = list; }

    private Set<CraftIpBanEntry> all() {
        Set<CraftIpBanEntry> out = new HashSet<>();
        if (list == null) for (var e : access().bannedIps()) out.add(new CraftIpBanEntry(e.ip(), e));
        else for (String ip : list.getUserList()) {
            var e = (net.minecraft.server.players.IpBanListEntry) list.get(ip);
            if (e != null) out.add(new CraftIpBanEntry(ip, e, list));
        }
        return out;
    }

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
        if (list != null) {
            var own = (net.minecraft.server.players.IpBanListEntry) list.get(target);
            return own == null ? null : new CraftIpBanEntry(target, own, list);
        }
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
        if (list != null) {
            var own = new net.minecraft.server.players.IpBanListEntry(target, new Date(), blankToNull(source), expires, blankToNull(reason));
            list.add(own);
            return new CraftIpBanEntry(target, own, list);
        }
        access().addIpBan(target, blankToNull(reason), expires != null ? expires.toInstant() : null, blankToNull(source), null);
        return getBanEntry(target);
    }

    @Override
    public Set<BanEntry> getBanEntries() { return new HashSet<>(all()); }

    @Override
    public Set<BanEntry<InetAddress>> getEntries() { return new HashSet<>(all()); }

    @Override
    public boolean isBanned(InetAddress target) {
        com.google.common.base.Preconditions.checkArgument(target != null, "Target cannot be null");
        return isBanned(target.getHostAddress());
    }

    @Override
    public boolean isBanned(String target) {
        com.google.common.base.Preconditions.checkArgument(target != null, "Target cannot be null");
        return list != null ? list.isBanned(target) : access().isIpBanned(target);
    }

    @Override
    public void pardon(InetAddress target) {
        com.google.common.base.Preconditions.checkArgument(target != null, "Target cannot be null");
        pardon(target.getHostAddress());
    }

    @Override
    public void pardon(String target) {
        com.google.common.base.Preconditions.checkArgument(target != null, "Target cannot be null");
        if (list != null) list.remove(target);
        else access().unbanIp(target);
    }
}

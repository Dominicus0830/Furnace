// 바닐라 DedicatedPlayerList 의 목록 부분 — 기동 시 바닐라와 같은 순서로 밴·OP·화이트리스트를 읽고 다시 쓴다.
// 로그인 게이트(밴/화이트리스트/인원)와 OP 판정이 여기 목록을 본다.
package org.domi.furnace.server.players;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.domi.furnace.server.config.ServerPropertiesFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.server.dedicated.DedicatedPlayerList")
public final class PlayerLists {

    private static final Logger log = LoggerFactory.getLogger(PlayerLists.class);

    private final UserBanList bans;
    private final IpBanList ipBans;
    private final ServerOpList ops;
    private final UserWhiteList whitelist;
    private final ServerPropertiesFile settings;
    private volatile boolean doWhiteList;
    private final Path directory;

    /** 화이트리스트가 바뀌거나 쓰일 때 불리는 쪽(플러그인 이벤트). */
    public interface Listener {
        /** 켜거나 끄기 직전. */
        default void whitelistToggled(boolean enabled) {}

        /** 넣거나 빼기 직전. 거짓이면 바꾸지 않는다. */
        default boolean whitelistChanging(GameProfile profile, boolean added) { return true; }

        /** 접속 검사. 들여보내면 null, 아니면 쫓아낼 문구. message 는 기본 문구다. */
        default org.domi.furnace.api.text.Text whitelistChecked(GameProfile profile, boolean enabled, boolean whitelisted, boolean op, org.domi.furnace.api.text.Text message) {
            return whitelisted ? null : message;
        }
    }

    private volatile Listener listener = new Listener() {};

    public void listener(Listener l) {
        this.listener = l;
        whitelist.changing(l::whitelistChanging);
    }

    /** 목록이 바뀔 때 관리 접속에 알린다(바닐라 NotificationService). */
    public void notifications(org.domi.furnace.server.management.ServerNotifications n) {
        ops.changes((e, added) -> {
            if (added) n.playerOped(e);
            else n.playerDeoped(e);
        });
        whitelist.changes((e, added) -> {
            if (added) n.playerAddedToAllowlist(e.getUser());
            else n.playerRemovedFromAllowlist(e.getUser());
        });
        bans.changes((e, added) -> {
            if (added) n.playerBanned(e);
            else n.playerUnbanned(e.getUser());
        });
        ipBans.changes((e, added) -> {
            if (added) n.ipBanned(e);
            else n.ipUnbanned(e.getUser());
        });
    }

    /** 서버 작업 디렉터리(목록 파일이 있는 곳). */
    public Path directory() { return directory; }

    /** dir: 서버 작업 디렉터리(바닐라는 현재 디렉터리 기준 상대 경로). */
    public PlayerLists(Path dir, ServerPropertiesFile settings) {
        this.directory = dir;
        this.settings = settings;
        this.bans = new UserBanList(dir.resolve("banned-players.json"));
        this.ipBans = new IpBanList(dir.resolve("banned-ips.json"));
        this.ops = new ServerOpList(dir.resolve("ops.json"));
        this.whitelist = new UserWhiteList(dir.resolve("whitelist.json"));
        this.doWhiteList = settings.get().whiteList.get();
        try { bans.load(); } catch (IOException e) { log.warn("Failed to load user banlist: ", e); }
        try { bans.save(); } catch (IOException e) { log.warn("Failed to save user banlist: ", e); }
        try { ipBans.load(); } catch (IOException e) { log.warn("Failed to load ip banlist: ", e); }
        try { ipBans.save(); } catch (IOException e) { log.warn("Failed to save ip banlist: ", e); }
        try { ops.load(); } catch (Exception e) { log.warn("Failed to load operators list: ", e); }
        reloadWhiteList();
        saveOps();
        if (!Files.exists(whitelist.getFile())) {
            try { whitelist.save(); } catch (Exception e) { log.warn("Failed to save white-list: ", e); }
        }
    }

    public UserBanList getBans() { return bans; }

    public IpBanList getIpBans() { return ipBans; }

    public ServerOpList getOps() { return ops; }

    public UserWhiteList getWhiteList() { return whitelist; }

    public boolean isUsingWhitelist() { return doWhiteList; }

    /** /whitelist on|off — server.properties 의 white-list 도 갱신해 저장한다. */
    public void setUsingWhiteList(boolean v) {
        listener.whitelistToggled(v);   // Paper WhitelistToggleEvent
        doWhiteList = v;
        settings.update(p -> p.whiteList.with(v));
    }

    /** Paper CraftServer.reload: 밴·IP 밴 목록을 파일에서 다시 읽는다. */
    public void reloadBans() {
        try { ipBans.load(); } catch (Exception e) { log.warn("Failed to load ip banlist: ", e); }
        try { bans.load(); } catch (Exception e) { log.warn("Failed to load user banlist: ", e); }
    }

    public void reloadWhiteList() {
        try { whitelist.load(); } catch (Exception e) { log.warn("Failed to load white-list: ", e); }
    }

    private void saveOps() {
        try { ops.save(); } catch (Exception e) { log.warn("Failed to save operators list: ", e); }
    }

    public void op(GameProfile profile, int level) {
        ops.add(new ServerOpListEntry(profile, level, ops.canBypassPlayerLimit(profile)));
        saveOps();
    }

    public void deop(GameProfile profile) {
        ops.remove(profile);
        saveOps();
    }

    public boolean isOp(GameProfile profile) { return ops.isListed(profile); }

    /** OP 레벨(목록에 없으면 0). */
    public int opLevel(GameProfile profile) {
        ServerOpListEntry e = ops.get(profile);
        return e != null ? e.getLevel() : 0;
    }

    private static final ThreadLocal<java.text.SimpleDateFormat> BAN_DATE_FORMAT =
            ThreadLocal.withInitial(() -> new java.text.SimpleDateFormat("yyyy-MM-dd 'at' HH:mm:ss z"));

    /**
     * 바닐라 PlayerList.canPlayerLogin — 밴 → 화이트리스트 → IP 밴 → 인원 순으로 검사하고, 막히면 사유(번역 컴포넌트), 통과면 null.
     */
    public org.domi.furnace.api.text.Text canPlayerLogin(java.net.SocketAddress address, GameProfile profile,
                                                                    int onlinePlayers, int maxPlayers) {
        Refusal r = loginRefusal(address, profile, onlinePlayers, maxPlayers);
        return r == null ? null : r.message();
    }

    /** 접속을 막은 까닭의 종류(Bukkit PlayerLoginEvent.Result 와 같은 갈래). */
    public enum RefusalKind { BANNED, WHITELIST, FULL }

    /** 접속을 막은 까닭과 문구. */
    public record Refusal(RefusalKind kind, org.domi.furnace.api.text.Text message) {}

    /** {@link #canPlayerLogin} 과 같은 검사를 하고 막은 까닭도 돌려준다. 통과면 null. */
    public Refusal loginRefusal(java.net.SocketAddress address, GameProfile profile, int onlinePlayers, int maxPlayers) {
        UserBanListEntry ban = bans.isListed(profile) ? bans.get(profile) : null;
        if (ban != null) {
            var t = org.domi.furnace.api.text.Text.translatable("multiplayer.disconnect.banned.reason", ban.getReasonMessage());
            if (ban.getExpires() != null) {
                t = t.append(org.domi.furnace.api.text.Text.translatable("multiplayer.disconnect.banned.expiration",
                        BAN_DATE_FORMAT.get().format(ban.getExpires())));
            }
            return new Refusal(RefusalKind.BANNED, t);
        }
        boolean op = ops.isListed(profile);
        var unlisted = listener.whitelistChecked(profile, doWhiteList, !doWhiteList || op || whitelist.isListed(profile), op,   // Paper ProfileWhitelistVerifyEvent
                org.domi.furnace.server.config.PaperSettings.current().whitelistText());
        if (unlisted != null) return new Refusal(RefusalKind.WHITELIST, unlisted);
        IpBanListEntry ipBan = address != null && ipBans.isBanned(address) ? ipBans.get(address) : null;
        if (ipBan != null) {
            var t = org.domi.furnace.api.text.Text.translatable("multiplayer.disconnect.banned_ip.reason", ipBan.getReasonMessage());
            if (ipBan.getExpires() != null) {
                t = t.append(org.domi.furnace.api.text.Text.translatable("multiplayer.disconnect.banned_ip.expiration",
                        BAN_DATE_FORMAT.get().format(ipBan.getExpires())));
            }
            return new Refusal(RefusalKind.BANNED, t);
        }
        if (onlinePlayers >= maxPlayers && !ops.canBypassPlayerLimit(profile)) {
            return new Refusal(RefusalKind.FULL, org.domi.furnace.server.config.PaperSettings.current().serverFullText());
        }
        return null;
    }

    /** 화이트리스트를 쓰지 않거나, OP 이거나, 목록에 있으면 참. */
    public boolean isWhiteListed(GameProfile profile) {
        return !doWhiteList || ops.isListed(profile) || whitelist.isListed(profile);
    }
}

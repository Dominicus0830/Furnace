// 연결 처리에 필요한 서버 전역 설정·상태(온라인 모드 키·세션 서비스·사용자 목록·상태 응답 정보). 모든 연결이 공유한다.
package org.domi.furnace.server.net;

import org.domi.furnace.api.GameVersion;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.domi.furnace.server.config.ServerProperties;
import org.domi.furnace.server.net.auth.Crypt;
import org.domi.furnace.server.net.auth.SessionService;
import org.domi.furnace.server.players.GameProfile;
import org.domi.furnace.server.players.GameProfileCache;
import org.domi.furnace.server.players.PlayerLists;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ServerLoginContext {

    private static final Logger log = LoggerFactory.getLogger(ServerLoginContext.class);
    /** 상태 응답 sample 에서 목록 공개를 거부한 플레이어 대신 쓰는 익명 프로필(바닐라 MinecraftServer.ANONYMOUS_PLAYER_PROFILE). */
    static final GameProfile ANONYMOUS = new GameProfile(new UUID(0L, 0L), "Anonymous Player");

    /** 정품 확인·프록시 막기·로그인 열쇠 — 서버를 켠 뒤에도 플러그인이 바꾼다(바닐라 MinecraftServer 의 세터). 바꾼 뒤 시작하는 로그인부터 쓰인다. */
    volatile boolean onlineMode;
    volatile boolean preventProxyConnections;
    volatile boolean acceptsTransfers;
    volatile boolean enableStatus;
    volatile boolean hideOnlinePlayers;
    final boolean enforceSecureChat;
    final boolean logIps;
    /** 접속 가능 인원·MOTD 원문 — 서버를 켠 뒤에도 플러그인이 바꾼다(Bukkit setMaxPlayers·setMotd). 바꾼 값은 저장하지 않는다(바닐라·Paper 처럼 server.properties 는 그대로). */
    volatile int maxPlayers;
    volatile String motd;
    volatile KeyPair keyPair;
    final SessionService sessions;
    final PlayerLists lists;
    final GameProfileCache profileCache;
    final String favicon;
    /** 명령·서버 상태 핸들(테스트에서는 null 일 수 있다). */
    volatile org.domi.furnace.server.ServerCore core;

    public ServerLoginContext core(org.domi.furnace.server.ServerCore core) {
        this.core = core;
        if (core != null) core.attachLogin(this);
        return this;
    }

    public int maxPlayers() { return maxPlayers; }

    public void maxPlayers(int max) { this.maxPlayers = max; }

    /** 아래 셋은 관리 접속(serversettings)이 켠 뒤에 바꾼다. */
    public void acceptsTransfers(boolean value) { this.acceptsTransfers = value; }

    public void enableStatus(boolean value) { this.enableStatus = value; }

    public void hideOnlinePlayers(boolean value) { this.hideOnlinePlayers = value; }

    public void onlineMode(boolean value) { this.onlineMode = value; }

    public boolean preventProxyConnections() { return preventProxyConnections; }

    public void preventProxyConnections(boolean value) { this.preventProxyConnections = value; }

    /** 로그인 암호화에 쓰는 서버 열쇠 쌍. */
    public KeyPair keyPair() { return keyPair; }

    public void keyPair(KeyPair keys) { this.keyPair = java.util.Objects.requireNonNull(keys, "keyPair"); }

    /** MOTD 원문(motd-format 에 따라 해석되기 전의 문자열). */
    public String motd() { return motd; }

    public void motd(String raw) { this.motd = java.util.Objects.requireNonNull(raw, "motd"); }

    /** 서버 아이콘 data URI(없으면 null). */
    public String favicon() { return favicon; }

    /** server.properties 의 리소스 팩(없으면 null). 바닐라처럼 기동 때 한 번 읽는다. */
    volatile ServerProperties.ResourcePackInfo resourcePack;

    public ServerProperties.ResourcePackInfo resourcePack() { return resourcePack; }

    public ServerLoginContext resourcePack(ServerProperties.ResourcePackInfo info) {
        this.resourcePack = info;
        return this;
    }

    /** 접속 방어 설정(단계별 패킷 속도·크기·시간 초과, 길이 상한, PROXY 프로토콜). 기본은 지금까지의 동작. */
    /**
     * 시험 전용: 플레이 진입 때 플레이어의 게임 프로필을 바꿔 넣는다(엔티티 UUID·접속 이름은 그대로). 엔티티 UUID 와 프로필을 나눈 호출처
     * 분류(T-141 E11c-2a)를 검사한다. null 이면 하지 않는다(운영 서버는 늘 null).
     */
    volatile java.util.function.UnaryOperator<GameProfile> profileForTest;

    public ServerLoginContext profileForTest(java.util.function.UnaryOperator<GameProfile> hook) {
        this.profileForTest = hook;
        return this;
    }

    volatile ConnectionLimits limits = ConnectionLimits.DEFAULT;

    public ServerLoginContext limits(ConnectionLimits limits) {
        this.limits = limits == null ? ConnectionLimits.DEFAULT : limits;
        return this;
    }

    public ConnectionLimits limits() { return limits; }

    /** null 이면 Velocity 포워딩 꺼짐. */
    volatile org.domi.furnace.server.net.auth.VelocityForwarding velocity;
    private final Random random = new Random();

    public ServerLoginContext(boolean onlineMode, boolean preventProxyConnections, boolean acceptsTransfers, boolean enableStatus,
                              boolean hideOnlinePlayers, boolean enforceSecureChat, boolean logIps, int maxPlayers, String motd,
                              KeyPair keyPair, SessionService sessions, PlayerLists lists, GameProfileCache profileCache,
                              String favicon) {
        this.onlineMode = onlineMode;
        this.preventProxyConnections = preventProxyConnections;
        this.acceptsTransfers = acceptsTransfers;
        this.enableStatus = enableStatus;
        this.hideOnlinePlayers = hideOnlinePlayers;
        this.enforceSecureChat = enforceSecureChat;
        this.logIps = logIps;
        this.maxPlayers = maxPlayers;
        this.motd = motd;
        this.keyPair = keyPair;
        this.sessions = sessions;
        this.lists = lists;
        this.profileCache = profileCache;
        this.favicon = favicon;
    }

    /** Velocity 모던 포워딩 비밀(빈 값이면 끔). */
    public ServerLoginContext velocitySecret(String secret) {
        if (bungeecord && secret != null && !secret.isEmpty()) throw new IllegalStateException("BungeeCord forwarding and Velocity forwarding cannot both be enabled");
        this.velocity = secret == null || secret.isEmpty() ? null : new org.domi.furnace.server.net.auth.VelocityForwarding(secret);
        return this;
    }

    /** 프록시를 거치지 않은 접속에 보이는 안내문(furnace.properties proxy-required-message, 빈 값 = 기본 문구). */
    private volatile String proxyRequiredMessage = "";

    public ServerLoginContext proxyRequiredMessage(String message) {
        this.proxyRequiredMessage = message == null ? "" : message;
        return this;
    }

    String proxyRequiredMessageOr(String fallback) {
        return proxyRequiredMessage.isEmpty() ? fallback : proxyRequiredMessage;
    }

    final ReconnectThrottle throttle = new ReconnectThrottle();

    /** BungeeCord 레거시 IP 포워딩(Spigot settings.bungeecord). 켜면 핸드셰이크 주소 칸에서 실제 IP·UUID·속성을 읽는다. */
    volatile boolean bungeecord;

    public ServerLoginContext bungeecord(boolean enabled) {
        if (enabled && velocity != null) throw new IllegalStateException("BungeeCord forwarding and Velocity forwarding cannot both be enabled");
        this.bungeecord = enabled;
        return this;
    }

    /** 테스트·내장용: 오프라인, 목록 검사 없음. */
    public static ServerLoginContext offline(String motd) {
        return new ServerLoginContext(false, false, false, true, false, false, true, 20, motd,
                null, null, null, null, null);
    }

    /** server.properties 로 만든다. keys 는 기동 초반에 만든 서버 키 쌍(바닐라 "Generating keypair"). */
    public static ServerLoginContext fromProperties(ServerProperties p, KeyPair keys, PlayerLists lists, GameProfileCache cache,
                                                    Path iconFile) {
        // 서명 채팅 강제는 Mojang 프로필 공개키를 검증할 수 있어야 한다(2-5 에서 키 조회와 함께 켠다).
        return new ServerLoginContext(p.onlineMode, p.preventProxyConnections, p.acceptsTransfers, p.enableStatus,
                p.hideOnlinePlayers, false, p.logIps, p.maxPlayers, p.motd, keys, new SessionService(), lists, cache,
                loadFavicon(iconFile)).resourcePack(p.serverResourcePackInfo.orElse(null));
    }

    /** server-icon.png(64x64)를 PNG 로 다시 인코딩해 data URI 로. 없거나 크기가 다르면 null. */
    static String loadFavicon(Path file) {
        if (file == null || !Files.isRegularFile(file)) return null;
        try {
            BufferedImage img = ImageIO.read(file.toFile());
            if (img.getWidth() != 64) throw new IllegalStateException("Must be 64 pixels wide");
            if (img.getHeight() != 64) throw new IllegalStateException("Must be 64 pixels high");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(img, "PNG", out);
            return "data:image/png;base64," + java.util.Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (Exception e) {
            log.error("Couldn't load server icon", e);
            return null;
        }
    }

    /** server_data 패킷용 아이콘 PNG 바이트(없으면 null). */
    byte[] faviconBytes() {
        if (favicon == null) return null;
        int comma = favicon.indexOf(',');
        return java.util.Base64.getDecoder().decode(favicon.substring(comma + 1));
    }

    /**
     * 바닐라 ServerStatus JSON — description, players{max, online, sample?}, version, favicon?, enforcesSecureChat.
     * sample: 접속자 중 임의 시작점부터 최대 sample-count 명(기본 12), 목록 공개를 끈 사람은 익명, 섞어서. hide-online-players 면 생략.
     */
    String statusJson(List<GameProfile> online, List<Boolean> allowsListing) {
        return statusJson(online, allowsListing, org.domi.furnace.server.plugin.GameEvents.NONE, (java.net.InetAddress) null);
    }

    /** 플러그인 ServerListPingEvent 가 MOTD·인원·목록 숨김을 바꿀 수 있다(바꾸지 않으면 위와 같은 JSON). */
    String statusJson(List<GameProfile> online, List<Boolean> allowsListing, org.domi.furnace.server.plugin.GameEvents events, java.net.InetAddress address) {
        return statusJson(online, allowsListing, events, new org.domi.furnace.server.plugin.GameEvents.StatusRequest(address, null, 0, -1));
    }

    /** 위와 같고, 핸드셰이크 값(접속 주소·프로토콜)을 이벤트에 보인다. 처리기가 취소하면 null(응답을 보내지 않는다). */
    String statusJson(List<GameProfile> online, List<Boolean> allowsListing, org.domi.furnace.server.plugin.GameEvents events,
                      org.domi.furnace.server.plugin.GameEvents.StatusRequest req) {
        // 바닐라·Paper 처럼 sample 을 먼저 만들고(난수 순서 그대로) 이벤트가 고칠 수 있게 한다
        List<GameProfile> sample = new ArrayList<>();
        if (!online.isEmpty()) {
            int n = Math.min(online.size(), org.domi.furnace.server.config.PaperSettings.current().sampleCount());
            int start = online.size() - n == 0 ? 0 : random.nextInt(online.size() - n + 1);
            for (int i = 0; i < n; i++) sample.add(allowsListing.get(start + i) ? online.get(start + i) : ANONYMOUS);
            Collections.shuffle(sample, random);
        }
        var ov = events.serverListPing(req, motd, online.size(), maxPlayers, hideOnlinePlayers, sample);
        if (ov != null && ov.cancelled()) return null;
        if (ov != null && ov.sample() != null) sample = ov.sample();
        JsonObject o = new JsonObject();
        if (ov != null && ov.motdJson() != null) o.add("description", com.google.gson.JsonParser.parseString(ov.motdJson()));
        else if (Motd.isRich()) o.add("description", com.google.gson.JsonParser.parseString(Motd.parse(motd).toJson()));
        else o.add("description", new JsonPrimitive(motd));
        JsonObject players = new JsonObject();
        players.addProperty("max", ov != null ? ov.max() : maxPlayers);
        players.addProperty("online", ov != null ? ov.online() : online.size());
        boolean hide = ov != null ? ov.hidePlayers() : hideOnlinePlayers;
        if (!hide && !sample.isEmpty()) {
            JsonArray arr = new JsonArray();
            for (GameProfile g : sample) {
                JsonObject e = new JsonObject();
                e.addProperty("id", g.id().toString());
                e.addProperty("name", g.name());
                arr.add(e);
            }
            players.add("sample", arr);
        }
        o.add("players", players);
        JsonObject version = new JsonObject();
        version.addProperty("name", ov != null && ov.versionName() != null ? ov.versionName() : GameVersion.MINECRAFT);
        version.addProperty("protocol", ov != null ? ov.protocol() : GameVersion.PROTOCOL);
        o.add("version", version);
        if (favicon != null) o.addProperty("favicon", favicon);
        o.addProperty("enforcesSecureChat", core != null ? core.enforceSecureProfile() : enforceSecureChat);
        return o.toString();
    }
}

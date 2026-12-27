// 접속 방어 설정: 단계별 패킷 속도·프레임 크기·시간 초과, 채팅·명령·아이템 길이 상한, PROXY 프로토콜.
// 기본값은 전부 지금까지의 동작(= 바닐라와 같은 결과)이다. 바닐라보다 조이는 값은 furnace.properties 에서 직접 켠다.
package org.domi.furnace.server.net;

import org.domi.furnace.server.i18n.Lang;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.function.Consumer;
import org.domi.furnace.server.net.protocol.ConnectionState;

public final class ConnectionLimits {

    /** 프레임 하드 상한 — 바닐라 21비트 길이(2 MiB). FrameDecoder 도 같은 값으로 자른다. */
    public static final int HARD_FRAME_MAX = 2 * 1024 * 1024;
    /** 바닐라 채팅·명령 문자열 상한(ServerboundChatPacket·ServerboundChatCommandPacket). */
    public static final int VANILLA_CHAT_LENGTH = 256;

    // 단계별 기본 프레임 상한. 핸드셰이크·상태는 기존 값(ConnectionHandler), 로그인은 바닐라가 받아 주는 가장 큰 패킷 크기.
    // 로그인: 서버 쪽 질의 응답 한 개(바닐라 ServerboundCustomQueryAnswerPacket 페이로드 1 MiB) + id·질의 번호.
    static final int LOGIN_FRAME_DEFAULT = 1 + 5 + 1 + 1_048_576;

    /** 한 접속 단계의 제한. 0 은 "제한 없음"(속도·시간) 이다. */
    public record StateLimits(int packetsPerSecond, int packetsBurst, int maxFrameBytes, int timeoutSeconds) {}

    private static final String[] STATE_KEYS = {"handshake", "status", "login", "play"};

    private final StateLimits[] states = new StateLimits[4];
    private int readTimeoutSeconds = 30;
    private int vanillaRateLimit;        // server.properties rate-limit(0 = 끔)
    private int chatLength = VANILLA_CHAT_LENGTH;
    private int commandLength = VANILLA_CHAT_LENGTH;
    private int useWindowMs = 300;       // Paper spam-limiter.incoming-packet-threshold. 0 = 끔(바닐라)
    private int displayNameLength;       // 0 = 바닐라(추가 상한 없음)
    private int itemNameLength;
    private int loreLineLength;
    private int bookPageLength;
    private int bookAuthorLength;
    private int bytesPerSecond = 8 * 1024 * 1024;   // 압축을 푼 뒤 바이트. 0 = 끔(바닐라)
    private int bytesBurst = 32 * 1024 * 1024;
    private int tabSpam = 500;           // Paper spam-limiter.tab-spam-limit. 0 = 끔(바닐라)
    private int recipeSpam = 20;         // Paper spam-limiter.recipe-spam-limit. 0 = 끔(바닐라)
    private int bookPageBytes = 2560;    // Paper item-validation.book-size.page-max. 0 = 끔(바닐라)
    private int bookTotalPercent = 98;   // Paper item-validation.book-size.total-multiplier 0.98
    /** limits.packet-overrides(Paper packet-limiter.overrides): 패킷 번호 → 그 패킷만의 속도 제한. 비면 없음. */
    private Map<Integer, PacketRule> packetRules = Map.of();

    /** 초당 평균 rate 개, interval 초 치까지 몰아서 받는다. 넘으면 kick 이면 끊고 아니면 그 패킷만 버린다. */
    public record PacketRule(double rate, double interval, boolean kick) {}

    public Map<Integer, PacketRule> packetRules() { return packetRules; }

    private int reconnectThrottle = 4000; // bukkit.yml settings.connection-throttle(ms). 0·음수 = 끔
    private boolean proxyProtocol;
    private List<Cidr> proxyTrusted = List.of();

    private ConnectionLimits() {
        states[0] = new StateLimits(200, 400, ConnectionHandler.HANDSHAKE_FRAME_MAX, 0);
        states[1] = new StateLimits(200, 400, ConnectionHandler.STATUS_FRAME_MAX, 0);
        states[2] = new StateLimits(200, 400, LOGIN_FRAME_DEFAULT, 30);   // 바닐라 slow_login(600틱)
        states[3] = new StateLimits(200, 400, HARD_FRAME_MAX, 0);
    }

    /** 지금까지의 동작과 같은 기본값. */
    public static final ConnectionLimits DEFAULT = new ConnectionLimits();

    public StateLimits of(ConnectionState s) { return states[s.ordinal()]; }
    public int readTimeoutSeconds() { return readTimeoutSeconds; }
    /** server.properties rate-limit(초당 패킷 평균 상한, 0 = 끔). */
    public int vanillaRateLimit() { return vanillaRateLimit; }
    public int chatLength() { return chatLength; }
    public int commandLength() { return commandLength; }
    /** 우클릭 요청을 세는 창(밀리초). 이 안에 아홉 개를 넘으면 버린다({@link UseLimiter}). 0 = 끔. */
    public int useWindowMs() { return useWindowMs; }
    public int displayNameLength() { return displayNameLength; }
    public int itemNameLength() { return itemNameLength; }
    public int loreLineLength() { return loreLineLength; }
    public int bookPageLength() { return bookPageLength; }
    public int bookAuthorLength() { return bookAuthorLength; }
    /** 연결 하나가 보내는 바이트(압축을 푼 뒤)의 초당 상한과 한꺼번에 받아 주는 양. 초당 상한 0 = 끔. */
    public int bytesPerSecond() { return bytesPerSecond; }
    public int bytesBurst() { return bytesBurst; }
    /** 자동완성 요청을 모아 받아 주는 수(틱마다 하나씩 준다). 0 = 끔. */
    public int tabSpam() { return tabSpam; }
    /** 조합법 놓기 요청을 모아 받아 주는 수(틱마다 하나씩 준다). 0 = 끔. */
    public int recipeSpam() { return recipeSpam; }
    /** 책 크기 계산의 한 쪽 바이트와 쪽마다 더해 주는 비율(퍼센트) — {@link BookLimits}. 바이트 0 = 끔. */
    public int bookPageBytes() { return bookPageBytes; }
    public int bookTotalPercent() { return bookTotalPercent; }
    public int reconnectThrottle() { return reconnectThrottle; }
    public boolean proxyProtocol() { return proxyProtocol; }
    public List<Cidr> proxyTrusted() { return proxyTrusted; }

    /** 아이템 안의 글자 수 상한이 하나라도 켜져 있나(꺼져 있으면 검사 자체를 건너뛴다). */
    public boolean itemValidationEnabled() {
        return displayNameLength > 0 || itemNameLength > 0 || loreLineLength > 0 || bookPageLength > 0 || bookAuthorLength > 0;
    }

    /** 이 주소가 PROXY 헤더를 보내도 되는 앞단인가(목록이 비면 모두 허용). */
    public boolean proxyTrusts(InetAddress a) {
        if (proxyTrusted.isEmpty()) return true;
        if (a == null) return false;
        for (Cidr c : proxyTrusted) if (c.contains(a)) return true;
        return false;
    }

    private ConnectionLimits copy() {
        ConnectionLimits c = new ConnectionLimits();
        System.arraycopy(states, 0, c.states, 0, states.length);
        c.readTimeoutSeconds = readTimeoutSeconds;
        c.vanillaRateLimit = vanillaRateLimit;
        c.chatLength = chatLength;
        c.commandLength = commandLength;
        c.useWindowMs = useWindowMs;
        c.displayNameLength = displayNameLength;
        c.itemNameLength = itemNameLength;
        c.loreLineLength = loreLineLength;
        c.bookPageLength = bookPageLength;
        c.bookAuthorLength = bookAuthorLength;
        c.bytesPerSecond = bytesPerSecond;
        c.bytesBurst = bytesBurst;
        c.tabSpam = tabSpam;
        c.recipeSpam = recipeSpam;
        c.packetRules = packetRules;
        c.bookPageBytes = bookPageBytes;
        c.bookTotalPercent = bookTotalPercent;
        c.proxyProtocol = proxyProtocol;
        c.proxyTrusted = proxyTrusted;
        return c;
    }

    /** server.properties 의 rate-limit 을 넣은 사본. */
    public ConnectionLimits withVanillaRateLimit(int perSecond) {
        ConnectionLimits c = copy();
        c.vanillaRateLimit = Math.max(0, perSecond);
        return c;
    }

    /** "place_recipe=5/4/drop,chat_command=2/10/kick": 이름=초당 개수/몰아받는 초/drop 또는 kick. Paper 의 클래스 이름(ServerboundPlaceRecipePacket)도 받는다. */
    private static Map<Integer, PacketRule> packetRules(String text, Consumer<String> warn) {
        if (text.isBlank()) return Map.of();
        Map<Integer, PacketRule> out = new java.util.HashMap<>();
        for (String part : text.split(",")) {
            if (part.isBlank()) continue;
            int eq = part.indexOf('=');
            String[] v = eq < 0 ? new String[0] : part.substring(eq + 1).strip().split("/");
            boolean kick = v.length == 3 && v[2].strip().equalsIgnoreCase("kick");
            if (v.length != 3 || !kick && !v[2].strip().equalsIgnoreCase("drop")) {
                throw new IllegalArgumentException(Lang.t("cfg.packet-override", part.strip()));
            }
            double rate, interval;
            try {
                rate = Double.parseDouble(v[0].strip());
                interval = Double.parseDouble(v[1].strip());
            } catch (NumberFormatException notNumber) {
                throw new IllegalArgumentException(Lang.t("cfg.packet-override", part.strip()));
            }
            if (!(rate > 0 && rate <= 1_000_000 && interval > 0 && interval <= 3600)) {
                throw new IllegalArgumentException(Lang.t("cfg.packet-override", part.strip()));
            }
            int id = packetId(part.substring(0, eq).strip());
            if (id < 0) warn.accept(Lang.t("cfg.packet-override-unknown", part.substring(0, eq).strip()));
            else out.put(id, new PacketRule(rate, interval, kick));
        }
        return Map.copyOf(out);
    }

    /** 게임 단계 서버행 패킷 이름("place_recipe" 또는 "ServerboundPlaceRecipePacket")의 번호. 모르면 -1. */
    public static int packetId(String name) {
        String n = name;
        if (n.startsWith("Serverbound")) {
            n = n.substring("Serverbound".length()).replace("Packet", "").replace('$', '_')
                    .replaceAll("(?<=[a-z0-9])(?=[A-Z])", "_");
        }
        n = n.toLowerCase(java.util.Locale.ROOT);
        for (var e : org.domi.furnace.api.packet.schema.ProtocolIds.current()
                .entries("game", org.domi.furnace.api.packet.PacketDirection.SERVERBOUND)) {
            if (e.wireName().substring(e.wireName().indexOf(':') + 1).equals(n)) return e.id();
        }
        return -1;
    }

    /** furnace.properties 에 있을 수 있는 접속 방어 키(설정 점검·오타 경고용). */
    public static Set<String> knownKeys() {
        List<String> keys = new ArrayList<>(List.of("connection.read-timeout-seconds", "connection.throttle-millis",
                "connection.bytes-per-second", "connection.bytes-burst",
                "limits.tab-spam", "limits.recipe-spam", "limits.packet-overrides", "limits.book.page-bytes", "limits.book.total-percent",
                "limits.chat-length", "limits.command-length", "limits.use-window-ms",
                "limits.item.display-name", "limits.item.item-name", "limits.item.lore-line",
                "limits.item.book-page", "limits.item.book-author",
                "proxy-protocol", "proxy-protocol.trusted"));
        for (String s : STATE_KEYS) {
            keys.add("connection." + s + ".packets-per-second");
            keys.add("connection." + s + ".packets-burst");
            keys.add("connection." + s + ".max-frame-bytes");
            if (!s.equals("play")) keys.add("connection." + s + ".timeout-seconds");
        }
        return Set.copyOf(keys);
    }

    /** furnace.properties 를 읽는다(파일이 없으면 기본값). 잘못된 값은 IllegalArgumentException. */
    public static ConnectionLimits load(Path file, Consumer<String> warn) {
        if (!Files.exists(file)) return DEFAULT;
        Properties p = org.domi.furnace.server.config.FurnaceProps.read(file);
        return fromProperties(p, warn);
    }

    public static ConnectionLimits fromProperties(Properties p, Consumer<String> warn) {
        ConnectionLimits c = new ConnectionLimits();
        c.readTimeoutSeconds = intKey(p, "connection.read-timeout-seconds", 30, 1, 3600);
        for (int i = 0; i < STATE_KEYS.length; i++) {
            String s = STATE_KEYS[i];
            StateLimits d = c.states[i];
            int rate = intKey(p, "connection." + s + ".packets-per-second", d.packetsPerSecond, 0, 1_000_000);
            int burst = intKey(p, "connection." + s + ".packets-burst", d.packetsBurst, 1, 10_000_000);
            int frame = intKey(p, "connection." + s + ".max-frame-bytes", d.maxFrameBytes, 16, Integer.MAX_VALUE);
            if (frame > HARD_FRAME_MAX) {
                warn.accept(Lang.t("cfg.frame-capped", "connection." + s + ".max-frame-bytes", frame, HARD_FRAME_MAX));
                frame = HARD_FRAME_MAX;
            }
            int timeout = s.equals("play") ? 0 : intKey(p, "connection." + s + ".timeout-seconds", d.timeoutSeconds, 0, 86_400);
            c.states[i] = new StateLimits(rate, burst, frame, timeout);
        }
        c.chatLength = intKey(p, "limits.chat-length", VANILLA_CHAT_LENGTH, 1, VANILLA_CHAT_LENGTH);
        c.commandLength = intKey(p, "limits.command-length", VANILLA_CHAT_LENGTH, 1, VANILLA_CHAT_LENGTH);
        c.useWindowMs = intKey(p, "limits.use-window-ms", 300, 0, 60_000);
        c.displayNameLength = intKey(p, "limits.item.display-name", 0, 0, 1_000_000);
        c.itemNameLength = intKey(p, "limits.item.item-name", 0, 0, 1_000_000);
        c.loreLineLength = intKey(p, "limits.item.lore-line", 0, 0, 1_000_000);
        c.bookPageLength = intKey(p, "limits.item.book-page", 0, 0, 1_000_000);
        c.bookAuthorLength = intKey(p, "limits.item.book-author", 0, 0, 1_000_000);
        c.bytesPerSecond = intKey(p, "connection.bytes-per-second", c.bytesPerSecond, 0, Integer.MAX_VALUE);
        // 압축을 푼 패킷 하나(8 MiB)보다 작으면 바닐라가 받는 패킷도 막힌다
        c.bytesBurst = intKey(p, "connection.bytes-burst", c.bytesBurst, org.domi.furnace.server.net.io.CompressionDecoder.MAX, Integer.MAX_VALUE);
        c.tabSpam = intKey(p, "limits.tab-spam", c.tabSpam, 0, 1_000_000);
        c.recipeSpam = intKey(p, "limits.recipe-spam", c.recipeSpam, 0, 1_000_000);
        c.packetRules = packetRules(p.getProperty("limits.packet-overrides", ""), warn);
        c.bookPageBytes = intKey(p, "limits.book.page-bytes", c.bookPageBytes, 0, 1_000_000);
        c.bookTotalPercent = intKey(p, "limits.book.total-percent", c.bookTotalPercent, 30, 100);
        c.reconnectThrottle = intKey(p, "connection.throttle-millis", c.reconnectThrottle, -1, 86_400_000);
        c.proxyProtocol = boolKey(p, "proxy-protocol", false);
        String trusted = p.getProperty("proxy-protocol.trusted", "").strip();
        if (!trusted.isEmpty()) {
            List<Cidr> list = new ArrayList<>();
            for (String part : trusted.split(",")) {
                String t = part.strip();
                if (!t.isEmpty()) list.add(Cidr.parse(t));
            }
            c.proxyTrusted = List.copyOf(list);
        }
        if (!c.proxyProtocol && p.containsKey("proxy-protocol.trusted")) {
            warn.accept(Lang.t("cfg.trusted-needs-proxy"));
        }
        return c;
    }

    private static int intKey(Properties p, String key, int def, int min, int max) {
        String v = p.getProperty(key);
        if (v == null) return def;
        long n;
        try {
            n = Long.parseLong(v.strip());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(Lang.t("cfg.not-number", key, v), e);
        }
        if (n < min || n > max) {
            throw new IllegalArgumentException(Lang.t("cfg.out-of-range", key, n, min, max));
        }
        return (int) n;
    }

    private static boolean boolKey(Properties p, String key, boolean def) {
        String v = p.getProperty(key);
        if (v == null) return def;
        String t = v.strip().toLowerCase(Locale.ROOT);
        if (t.equals("true")) return true;
        if (t.equals("false")) return false;
        throw new IllegalArgumentException(Lang.t("cfg.invalid-bool", key, v));
    }

    /** IP 대역(CIDR). 접두 길이를 생략하면 그 주소 하나. */
    public record Cidr(byte[] network, int prefix) {

        public static Cidr parse(String text) {
            String addr = text;
            int slash = text.indexOf('/');
            Integer prefix = null;
            if (slash >= 0) {
                addr = text.substring(0, slash);
                try {
                    prefix = Integer.parseInt(text.substring(slash + 1).strip());
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException(Lang.t("cfg.trusted-prefix-nan", text), e);
                }
            }
            // 이름 조회를 피한다: 숫자 주소만 받는다(DNS 가 기동을 막거나 바뀌지 않게).
            if (!addr.strip().matches("[0-9a-fA-F:.]+")) {
                throw new IllegalArgumentException(Lang.t("cfg.trusted-ip-only", text));
            }
            byte[] bytes;
            try {
                bytes = InetAddress.getByName(addr.strip()).getAddress();
            } catch (UnknownHostException e) {
                throw new IllegalArgumentException(Lang.t("cfg.trusted-bad-address", text), e);
            }
            int max = bytes.length * 8;
            int pre = prefix == null ? max : prefix;
            if (pre < 0 || pre > max) {
                throw new IllegalArgumentException(Lang.t("cfg.trusted-prefix-range", max, text));
            }
            return new Cidr(bytes, pre);
        }

        public boolean contains(InetAddress a) {
            byte[] b = a.getAddress();
            // IPv4 대역은 IPv4-mapped IPv6 로 들어온 주소와도 맞춘다.
            if (b.length == 16 && network.length == 4 && isV4Mapped(b)) b = java.util.Arrays.copyOfRange(b, 12, 16);
            if (b.length != network.length) return false;
            int full = prefix / 8;
            for (int i = 0; i < full; i++) if (b[i] != network[i]) return false;
            int rem = prefix % 8;
            if (rem == 0) return true;
            int mask = (0xFF << (8 - rem)) & 0xFF;
            return (b[full] & mask) == (network[full] & mask);
        }

        private static boolean isV4Mapped(byte[] b) {
            for (int i = 0; i < 10; i++) if (b[i] != 0) return false;
            return b[10] == (byte) 0xFF && b[11] == (byte) 0xFF;
        }
    }
}

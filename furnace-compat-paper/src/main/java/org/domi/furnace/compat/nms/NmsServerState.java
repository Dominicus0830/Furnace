package org.domi.furnace.compat.nms;

import net.minecraft.server.MinecraftServer;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.api.internal.Internals;
import org.domi.furnace.compat.CompatInternals;

/**
 * 필드 리다이렉트 대상(명세 {@code =>} 줄 — 서버 영역): {@code MinecraftServer} 의 설정성 필드를 서버 값으로 보여 준다.
 * 바닐라는 이 값들을 시작할 때 {@code server.properties} 에서 읽어 필드에 넣는다 — 같은 파일 사본({@link Internals#serverProperties})에서 같은 규칙으로 읽는다.
 */
public final class NmsServerState {

    private NmsServerState() {}

    /** {@code MinecraftServer.playerIdleTimeout}: 서버의 잠수 제한(분). */
    public static int playerIdleTimeout(MinecraftServer self) { return CraftServer.INSTANCE.getIdleTimeout(); }

    public static void playerIdleTimeout(MinecraftServer self, int minutes) { CraftServer.INSTANCE.setIdleTimeout(minutes); }

    /** {@code MinecraftServer.motd}: 서버 접속 목록 소개글(Paper 는 글 객체). */
    public static net.kyori.adventure.text.Component motd(MinecraftServer self) { return CraftServer.INSTANCE.motd(); }

    public static void motd(MinecraftServer self, net.kyori.adventure.text.Component value) { CraftServer.INSTANCE.motd(value); }

    /** 플러그인이 바꾼 주소·포트 — Paper 도 켠 뒤에는 읽는 값만 바뀌고 듣는 소켓은 그대로다. */
    private static volatile java.util.Optional<String> localIp;
    private static volatile Integer port;

    /** {@code MinecraftServer.localIp}: {@code server-ip}(바닐라 {@code DedicatedServerProperties#serverIp}, 기본 빈 글). */
    public static String localIp(MinecraftServer self) {
        var set = localIp;
        return set != null ? set.orElse(null) : CompatInternals.get().serverProperties().getProperty("server-ip", "");
    }

    public static void localIp(MinecraftServer self, String value) { localIp = java.util.Optional.ofNullable(value); }

    /** {@code MinecraftServer.port}: 서버가 듣는 포트(바닐라 전용 서버는 시작 때 설정 값으로 맞춘다). */
    public static int port(MinecraftServer self) {
        Integer set = port;
        return set != null ? set : CompatInternals.get().serverSettings().port();
    }

    public static void port(MinecraftServer self, int value) { port = value; }

    /** {@code MinecraftServer.keyPair}: 로그인 암호화에 쓰는 서버 열쇠 쌍. 바꾸면 그 뒤에 시작하는 로그인부터 쓴다. */
    public static java.security.KeyPair keyPair(MinecraftServer self) { return CompatInternals.get().loginKeyPair(); }

    public static void keyPair(MinecraftServer self, java.security.KeyPair value) { CompatInternals.get().setLoginKeyPair(value); }

    /** {@code MinecraftServer.onlineMode}: 정품 확인(server.properties online-mode). 바꾸면 그 뒤에 시작하는 로그인부터 쓴다. */
    public static boolean onlineMode(MinecraftServer self) { return org.domi.furnace.compat.paper.Compat.furnace().onlineMode(); }

    public static void onlineMode(MinecraftServer self, boolean value) { CompatInternals.get().setOnlineMode(value); }

    /** {@code MinecraftServer.preventProxyConnections}: {@code prevent-proxy-connections}(기본 false). */
    public static boolean preventProxyConnections(MinecraftServer self) {
        return CompatInternals.get().preventProxyConnections();
    }

    public static void preventProxyConnections(MinecraftServer self, boolean value) { CompatInternals.get().setPreventProxyConnections(value); }

    private static volatile net.minecraft.server.Services services;

    /**
     * {@code MinecraftServer.services}: 세션 서비스·Mojang 공개키·프로필 저장소·사용자 캐시 묶음({@link NmsServices#create}). 처음 읽을 때 만든다
     * (얇은 껍데기에서는 레코드 생성자가 던진다). authlib 형식은 {@link NmsServices} 안에만 있어 이 클래스는 authlib 없이 링크된다.
     */
    public static net.minecraft.server.Services services(MinecraftServer self) {
        var s = services;
        if (s != null) return s;
        synchronized (NmsServerState.class) {
            if (services == null) {
                services = NmsServices.create(self);
            }
            return services;
        }
    }

    // ------------------------------------------------------------------ 틱 반복 상태(2026-12-18): Paper 몸통의 getTickCount·isRunning·getTickTimesNanos 등이 읽는다

    /** {@code MinecraftServer.tickCount}: 시작한 뒤 센 서버 틱(Furnace {@code currentTick} 과 같은 수). */
    public static int tickCount(MinecraftServer self) { return (int) org.domi.furnace.api.Furnace.server().currentTick(); }

    /** {@code MinecraftServer.running}: 종료(halt)가 시작되기 전까지 참. */
    public static boolean running(MinecraftServer self) { return !org.domi.furnace.api.Furnace.server().isStopping(); }

    /** {@code MinecraftServer.hasStopped}: stopServer 가 시작됐는가(Paper 는 halt 직후 같은 흐름에서 켠다) — Furnace 종료 시작과 같다. */
    public static boolean hasStopped(MinecraftServer self) { return org.domi.furnace.api.Furnace.server().isStopping(); }

    /**
     * {@code MinecraftServer.stopped}: runServer 가 끝난 뒤(플러그인을 다 끄고 월드를 저장한 다음)에야 참이 된다. 그때는 이 호환 계층도 내려가 있어
     * 플러그인 코드가 읽는 동안은 늘 거짓이다(Paper 에서도 onDisable·종료 이벤트 안에서는 거짓).
     */
    public static boolean stopped(MinecraftServer self) { return false; }

    /** {@code MinecraftServer.tickTimesNanos}: 최근 틱 시간 100칸(나노초) — Bukkit {@code getTickTimes} 와 같은 표본의 사본. */
    public static long[] tickTimesNanos(MinecraftServer self) { return org.domi.furnace.api.Furnace.server().tickControl().tickTimesNanos(); }

    /** {@code MinecraftServer.aggregatedTickTimesNanos}: 그 100칸의 합(바닐라는 칸을 갈 때마다 빼고 더한다). */
    public static long aggregatedTickTimesNanos(MinecraftServer self) {
        long sum = 0L;
        for (long n : tickTimesNanos(self)) sum += n;
        return sum;
    }

    /** {@code MinecraftServer.smoothedTickTimeMillis}: 틱 시간의 지수 평균(바닐라 0.8/0.2) 밀리초. */
    public static float smoothedTickTimeMillis(MinecraftServer self) {
        return (float) org.domi.furnace.api.Furnace.server().tickControl().averageTickNanos() / 1_000_000.0F;
    }

    /** {@code MinecraftServer.allowFlight}: {@code allow-flight}(바닐라 {@code DedicatedServerProperties#allowFlight}). */
    public static boolean allowFlight(MinecraftServer self) { return CraftServer.INSTANCE.getAllowFlight(); }

    public static void allowFlight(MinecraftServer self, boolean value) { CompatInternals.get().setAllowFlight(value); }

    /** {@code MinecraftServer.pvp}: {@code pvp}(기본 true). */
    public static boolean pvp(MinecraftServer self) {
        return CompatInternals.get().pvpSetting();
    }

    public static void pvp(MinecraftServer self, boolean value) { CompatInternals.get().setPvpSetting(value); }

    /** {@code PlayerList.viewDistance}: 서버 시야 거리(Furnace 서버의 현재 값). */
    public static int viewDistance(net.minecraft.server.players.PlayerList self) { return CraftServer.INSTANCE.getViewDistance(); }

    public static void viewDistance(net.minecraft.server.players.PlayerList self, int chunks) { org.domi.furnace.compat.paper.Compat.furnace().setViewDistance(chunks); }

    /** {@code PlayerList.simulationDistance}: 서버 시뮬레이션 거리. */
    public static int simulationDistance(net.minecraft.server.players.PlayerList self) { return CraftServer.INSTANCE.getSimulationDistance(); }

    public static void simulationDistance(net.minecraft.server.players.PlayerList self, int chunks) { org.domi.furnace.compat.paper.Compat.furnace().setSimulationDistance(chunks); }

    /** {@code MinecraftServer.isRestarting}: Paper 는 재시작 스크립트로 끌 때만 켠다 — Furnace 서버에는 재시작 명령이 없어 늘 거짓. */
    public static boolean isRestarting(MinecraftServer self) { return false; }

    /** {@code MinecraftServer.enforceWhitelist}: {@code enforce-whitelist}(Bukkit {@code isWhitelistEnforced}). */
    public static boolean enforceWhitelist(MinecraftServer self) { return CraftServer.INSTANCE.isWhitelistEnforced(); }

    public static void enforceWhitelist(MinecraftServer self, boolean value) { CraftServer.INSTANCE.setWhitelistEnforced(value); }

    /** {@code MinecraftServer.commandStorage}: 서버 명령 저장소에 잇는 저장소({@link NmsCommandStorage}). */
    public static net.minecraft.world.level.storage.CommandStorage commandStorage(MinecraftServer self) { return NmsCommandStorage.get(); }

    private static volatile net.minecraft.network.chat.ChatDecorator chatDecorator;

    /** {@code MinecraftServer.improvedChatDecorator}: 플러그인이 직접 채팅을 꾸밀 때 쓰는 객체(서버에 하나). */
    public static net.minecraft.network.chat.ChatDecorator improvedChatDecorator(MinecraftServer self) {
        var c = chatDecorator;
        if (c != null) return c;
        synchronized (NmsServerState.class) {
            if (chatDecorator == null) chatDecorator = new io.papermc.paper.adventure.ImprovedChatDecorator(self);
            return chatDecorator;
        }
    }

    /** {@code MinecraftServer.stopLock}: hasStopped 를 읽고 쓸 때 잡는 잠금(서버에 하나). */
    public static Object stopLock(MinecraftServer self) { return STOP_LOCK; }

    private static final Object STOP_LOCK = new Object();

    /** {@code MinecraftServer.serverThread}: 서버 틱을 도는 스레드(Furnace 전역 틱 스레드). */
    public static Thread serverThread(MinecraftServer self) { return CompatInternals.get().serverThread(); }

    /** {@code MinecraftServer.nextTickTimeNanos}: 다음 서버 틱 마감({@code System.nanoTime} 기준). */
    public static long nextTickTimeNanos(MinecraftServer self) { return CompatInternals.get().nextTickNanos(); }

    /** Paper {@code MinecraftServer.lastTick}: 마지막 서버 틱이 시작한 시각({@code System.nanoTime}). */
    public static long lastTick(MinecraftServer self) { return CompatInternals.get().lastTickStartNanos(); }

    /** {@code MinecraftServer.fixerUpper}: {@code DataFixers.getDataFixer()} 와 같은 객체. */
    public static com.mojang.datafixers.DataFixer fixerUpper(MinecraftServer self) { return net.minecraft.util.datafix.DataFixers.getDataFixer(); }

    private static final double[] RECENT_TPS = {20.0, 20.0, 20.0};

    /** Paper {@code MinecraftServer.recentTps}: 늘 같은 배열에 지금 1·5·15분 TPS 를 담아 준다(표본이 없으면 20). */
    public static double[] recentTps(MinecraftServer self) {
        double[] now = org.domi.furnace.compat.paper.Compat.furnace().tps().oneFiveFifteen();
        for (int i = 0; i < RECENT_TPS.length && i < now.length; i++) RECENT_TPS[i] = Double.isNaN(now[i]) ? 20.0 : now[i];
        return RECENT_TPS;
    }

    /** {@code MinecraftServer.levels}: 불러온 월드(차원 키 → 레벨)의 사본. */
    public static java.util.Map<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>, net.minecraft.server.level.ServerLevel> levels(MinecraftServer self) {
        var out = new java.util.LinkedHashMap<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>, net.minecraft.server.level.ServerLevel>();
        for (var l : self.getAllLevels()) out.put(l.dimension(), l);
        return java.util.Collections.unmodifiableMap(out);
    }

    /**
     * 바닐라 addLevel·removeLevel 이 새 표를 통째로 넣는다. 이미 불러온 월드를 다시 넣어 표가 그대로면 할 일이 없다(여기서 얻는 레벨은 모두 서버가 이미 돌린다).
     * 서버가 돌리지 않는 레벨을 끼우거나 월드를 표에서만 빼는 것은 할 수 없다.
     */
    public static void levels(MinecraftServer self,
                              java.util.Map<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>, net.minecraft.server.level.ServerLevel> value) {
        if (!levels(self).equals(value)) {
            throw new UnsupportedNmsCall("MinecraftServer#levels", "the level table follows the worlds the server runs - load or unload a world with Bukkit#createWorld or"
                    + " Bukkit#unloadWorld");
        }
    }

    /** {@code DedicatedServer.serverLinks}: 서버 링크 목록(Bukkit {@code getServerLinks} 와 같은 값의 사본). */
    public static net.minecraft.server.ServerLinks serverLinks(net.minecraft.server.dedicated.DedicatedServer self) {
        var known = net.minecraft.server.ServerLinks.KnownLinkType.values();
        var out = new java.util.ArrayList<net.minecraft.server.ServerLinks.Entry>();
        for (var l : org.domi.furnace.compat.paper.Compat.furnace().serverLinks().links()) {
            out.add(l.type() != null ? net.minecraft.server.ServerLinks.Entry.knownType(known[l.type().ordinal()], l.url())
                    : net.minecraft.server.ServerLinks.Entry.custom(net.minecraft.network.chat.Component.fromFurnace(l.label()), l.url()));
        }
        return new net.minecraft.server.ServerLinks(out);
    }

    /** {@code DedicatedServer.textFilterClient}: 바깥 글 거르기 서버(Realms 용) 연결 — Furnace 에는 없다. */
    public static net.minecraft.server.network.TextFilterClient textFilterClient(net.minecraft.server.dedicated.DedicatedServer self) { return null; }
}

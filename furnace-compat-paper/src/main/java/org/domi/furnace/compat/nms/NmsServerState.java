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

    /** {@code MinecraftServer.averageTickTime}: 틱 시간의 지수 평균(바닐라 0.8/0.2) 밀리초. */
    public static float averageTickTime(MinecraftServer self) {
        return (float) org.domi.furnace.api.Furnace.server().tickControl().averageTickNanos() / 1_000_000.0F;
    }

    /** {@code MinecraftServer.mayHaveDelayedTasks}: Furnace 는 다음 틱 전에 미뤄 둔 일을 몰아 하지 않는다. */
    public static boolean mayHaveDelayedTasks(MinecraftServer self) { return false; }

    private static volatile boolean forceTicks;

    /** {@code MinecraftServer.forceTicks}(CraftBukkit): 플러그인이 넣은 값. Furnace 틱은 남은 때를 보고 일을 멈추지 않으므로 이 값과 관계없이 늘 다 한다. */
    public static boolean forceTicks(MinecraftServer self) { return forceTicks; }

    public static void forceTicks(MinecraftServer self, boolean value) { forceTicks = value; }

    private static net.minecraft.util.FrameTimer frameTimer;
    private static long[] seenFrames = new long[100];

    /** {@code MinecraftServer.frameTimer}: 틱마다 걸린 시간을 적는 고리(서버에 하나). 물을 때 그사이의 틱을 서버 표본에서 옮겨 적는다. */
    public static net.minecraft.util.FrameTimer frameTimer(MinecraftServer self) {
        synchronized (NmsServerState.class) {
            if (frameTimer == null) frameTimer = new net.minecraft.util.FrameTimer();
            var server = org.domi.furnace.api.Furnace.server();
            long[] times = server.tickControl().tickTimesNanos();
            // 표본 고리는 region 틱마다 한 칸씩 돌아 어디까지 적었는지 틱 번호로 알 수 없다 — 앞서 본 고리와 달라진 칸만 순서대로 옮긴다
            for (int i = 0; i < times.length; i++) if (times[i] != seenFrames[i]) frameTimer.logFrameDuration(times[i]);
            seenFrames = times;
            return frameTimer;
        }
    }

    /** Paper {@code MinecraftServer.chatExecutor}: 채팅을 꾸미는 일꾼. Furnace 는 서버 비동기 실행기에 맡긴다. */
    public static java.util.concurrent.ExecutorService chatExecutor(MinecraftServer self) { return CHAT_EXECUTOR; }

    private static final java.util.concurrent.ExecutorService CHAT_EXECUTOR = new java.util.concurrent.AbstractExecutorService() {
        @Override public void execute(Runnable task) { org.domi.furnace.api.Furnace.server().asyncExecutor().execute(task); }

        // 서버의 실행기라 플러그인이 닫을 수 없다
        @Override public void shutdown() { throw new UnsupportedOperationException("the server owns this executor"); }

        @Override public java.util.List<Runnable> shutdownNow() { throw new UnsupportedOperationException("the server owns this executor"); }

        @Override public boolean isShutdown() { return false; }

        @Override public boolean isTerminated() { return false; }

        @Override public boolean awaitTermination(long timeout, java.util.concurrent.TimeUnit unit) { return false; }
    };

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

    /** {@code MinecraftServer.stopLock}: hasStopped 를 읽고 쓸 때 잡는 잠금(서버에 하나). */
    public static Object stopLock(MinecraftServer self) { return STOP_LOCK; }

    private static final Object STOP_LOCK = new Object();

    /** {@code MinecraftServer.serverThread}: 서버 틱을 도는 스레드(Furnace 전역 틱 스레드). */
    public static Thread serverThread(MinecraftServer self) { return CompatInternals.get().serverThread(); }

    /** {@code MinecraftServer.nextTickTime}: 다음 서버 틱 마감({@code Util.getMillis} 기준 밀리초). */
    public static long nextTickTime(MinecraftServer self) { return CompatInternals.get().nextTickNanos() / 1_000_000L; }

    /**
     * {@code nextTickTime} 쓰기. 플러그인은 오래 걸리는 일을 하면서 "멈춘 것이 아니다"라고 감시자(max-tick-time)에게 알리려고 지금 시각을 적는다 — 서버
     * 감시자에 그렇게 전한다. 틱 일정은 스레드마다 서버가 정하므로 바뀌지 않는다.
     */
    public static void nextTickTime(MinecraftServer self, long value) { CompatInternals.get().tickProgress(value * 1_000_000L); }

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

    /** {@code DedicatedServer.textFilterClient}: 바깥 글 거르기 서버(Realms 용) 연결 — Furnace 에는 없다. */
    public static net.minecraft.server.network.TextFilterClient textFilterClient(net.minecraft.server.dedicated.DedicatedServer self) { return null; }
}

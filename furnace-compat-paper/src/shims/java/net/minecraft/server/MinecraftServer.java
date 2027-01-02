package net.minecraft.server;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.level.ServerLevel;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;

/**
 * 서버 shim(Mojang 이름, H6 최소 표면): {@code ((CraftServer) Bukkit.getServer()).getServer()}, {@code MinecraftServer.getServer()}.
 * 읽기 질의만 있다. "서버 스레드에서 돌려라"·틱 수 같은 단일 틱 가정 표면은 Furnace 의 region 멀티스레드 모델로 같은 의미를 줄 수 없어 두지 않는다
 * (설계 H5 2.1 — 대체: Furnace 스케줄러·Bukkit 스케줄러). 예외: {@link #isSameThread()} 는 Paper 의 뜻("틱 스레드인가")이 Furnace 에도 그대로 있다(2번 묶음).
 */
class MinecraftServer {

    private static final System.Logger CHUNK_IO_LOG = System.getLogger("MinecraftServer");

    /** CraftBukkit 이 더한 필드: Bukkit 서버(실제 jar 9개가 읽는다 — compat-h4-coverage 4장). */
    public CraftServer server = CraftServer.INSTANCE;

    /** 바닐라 MinecraftServer.ServerResourcePackInfo: 서버 리소스 팩 설정 한 건(Paper CraftResourcePack 이 감싼다). */
    public record ServerResourcePackInfo(java.util.UUID id, String url, String hash, boolean isRequired, net.minecraft.network.chat.Component prompt) {}

    /**
     * Paper: 서버 인스턴스(생성자가 넣는다). 리플렉션으로 바로 읽는 플러그인이 있다(packetevents·GrimAC, 2026-12-21 실측) —
     * 이 클래스를 처음 쓸 때 서버 인스턴스를 만들어 둔다(아래 정적 블록).
     */
    private static MinecraftServer SERVER;

    /** 싱글플레이·공유 서버의 값 — 전용 서버는 채우지 않아 플러그인이 넣기 전까지 null 이다(바닐라와 같음). */
    private com.mojang.authlib.GameProfile singleplayerProfile;
    private String serverId;

    /** Paper: 최근 5·10·60초 틱 소요 시간(TabTPS·spark 식 플러그인이 리플렉션으로 읽는다). 서버의 틱 표본을 그대로 보인다. */
    public final TickTimes tickTimes5s = new TickTimes(100);
    public final TickTimes tickTimes10s = new TickTimes(200);
    public final TickTimes tickTimes60s = new TickTimes(1200);

    /** Paper: 최근 100 틱 소요 시간(나노초). */
    public long[] getTickTimesNanos() { return tickTimes5s.getTimes(); }

    /** Paper MinecraftServer.TickTimes: 틱 수로 칸을 고르는 고리 — 서버가 돌면 서버 표본(TickControl#tickTimesNanos(int))을 읽는다. */
    public static class TickTimes {
        private final long[] times;

        public TickTimes(int length) { this.times = new long[length]; }

        void add(int index, long time) { this.times[index % this.times.length] = time; }

        public long[] getTimes() {
            try {
                return org.domi.furnace.api.Furnace.server().tickControl().tickTimesNanos(this.times.length);
            } catch (IllegalStateException | IllegalArgumentException | UnsupportedOperationException notRunning) {
                return this.times.clone();   // 서버 없이 올린 시험·다른 길이
            }
        }

        public double getAverage() {
            long total = 0L;
            for (long value : getTimes()) total += value;
            return ((double) total / (double) this.times.length) * 1.0E-6D;
        }
    }

    protected MinecraftServer() {
        super("Server");
        SERVER = this;
    }

    private final ServerTickRateManager tickRateManager = new ServerTickRateManager(this);

    /** 바닐라 MinecraftServer#tickRateManager: 틱 속도·정지·step·sprint 를 다루는 관리자(서버 안에 하나). */
    public ServerTickRateManager tickRateManager() { return tickRateManager; }

    /**
     * CraftBukkit: 주 월드(오버월드)의 저장 손잡이 — 컨테이너·레벨 이름·경로({@link net.minecraft.world.level.storage.LevelStorageSource#furnaceAccess}).
     * 서버 없이 올린 시험이면 null.
     */
    public final net.minecraft.world.level.storage.LevelStorageSource.LevelStorageAccess storageSource = furnaceStorageSource();

    private static net.minecraft.world.level.storage.LevelStorageSource.LevelStorageAccess furnaceStorageSource() {
        org.domi.furnace.api.world.World overworld;
        try {
            overworld = org.domi.furnace.api.Furnace.server().world("minecraft:overworld");
        } catch (RuntimeException | LinkageError notRunning) {
            return null;   // 서버 없이 올린 시험
        }
        return overworld == null ? null
                : net.minecraft.world.level.storage.LevelStorageSource.furnaceAccess(overworld, net.minecraft.world.level.dimension.LevelStem.OVERWORLD);
    }

    /**
     * Paper·CraftBukkit 의 틱 수(정적 필드, N2b-6). 이 클래스를 처음 쓸 때부터 전역 스레드가 틱마다 서버 틱 수로 고쳐 쓴다
     * ({@code Bukkit.getCurrentTick()} 과 같은 값 — 그 전 틱 동안은 한 틱 늦을 수 있다).
     */
    public static int currentTick = furnaceStartTickMirror();

    private static int furnaceStartTickMirror() {
        try {
            var server = org.domi.furnace.api.Furnace.server();
            server.scheduler().global().runAtFixedRate(() -> currentTick = (int) server.currentTick(), 0, 1);
            return (int) server.currentTick();
        } catch (RuntimeException | LinkageError notRunning) {
            return 0;   // 서버 없이 올린 시험
        }
    }

    /** 바닐라: 주 스레드에 맡기는 실행기 — Furnace 는 전역 스레드(N2b-6). */
    public final java.util.concurrent.Executor executor = task ->
            org.domi.furnace.api.Furnace.server().scheduler().global().execute(org.domi.furnace.compat.thread.PrimaryThread.marked(task));

    /** 바닐라 BlockableEventLoop#execute: 주 스레드에 맡긴다 — Furnace 는 전역 스레드에서 돈다(Bukkit 주 스레드 작업과 같은 곳, N2b-6). */
    public void execute(Runnable task) { executor.execute(task); }

    /**
     * 바닐라 BlockableEventLoop#submit(Runnable): 주 스레드(Furnace 는 전역 스레드)에 맡기고 끝나면 완료되는 미래. 던진 오류는 미래의 실패가 된다
     * (AxGraves 같은 비동기 블록 쓰기 어댑터가 청크 마무리를 맡긴다).
     */
    public java.util.concurrent.CompletableFuture<Void> submit(Runnable task) {
        var f = new java.util.concurrent.CompletableFuture<Void>();
        execute(() -> {
            try {
                task.run();
                f.complete(null);
            } catch (Throwable t) {
                f.completeExceptionally(t);
            }
        });
        return f;
    }

    /** 바닐라 BlockableEventLoop#submit(Supplier). */
    public <V> java.util.concurrent.CompletableFuture<V> submit(java.util.function.Supplier<V> task) {
        var f = new java.util.concurrent.CompletableFuture<V>();
        execute(() -> {
            try {
                f.complete(task.get());
            } catch (Throwable t) {
                f.completeExceptionally(t);
            }
        });
        return f;
    }

    /**
     * 바닐라 BlockableEventLoop#executeBlocking: 주 스레드면 바로, 아니면 주 스레드(전역)에 맡기고 끝날 때까지 기다린다.
     * <b>Paper 와 다른 점</b>: 기다림은 최대 10초이고 넘으면 IllegalStateException(region 스레드가 전역 스레드를 무한히 기다려 교착하지 않게).
     */
    public void executeBlocking(Runnable task) {
        if (org.domi.furnace.compat.thread.PrimaryThread.isPrimary()) {
            task.run();
            return;
        }
        // 기다리는 동안 GlobalWait 표시 — region 스레드가 부르면 전역이 그 region 을 빌리려 기다리지 않고 곧바로 포기한다
        try (var waiting = org.domi.furnace.api.concurrent.GlobalWait.begin()) {
            submit(task).get(10, java.util.concurrent.TimeUnit.SECONDS);
        } catch (java.util.concurrent.TimeoutException e) {
            throw new IllegalStateException("MinecraftServer#executeBlocking: the global thread did not run the task within 10 s", e);
        } catch (java.util.concurrent.ExecutionException e) {
            if (e.getCause() instanceof RuntimeException r) throw r;
            if (e.getCause() instanceof Error r) throw r;
            throw new IllegalStateException(e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("MinecraftServer#executeBlocking: interrupted", e);
        }
    }

    /**
     * CraftBukkit: 플러그인이 다음 틱 주 스레드 일을 바로 넣는 대기열. 넣는 즉시 {@link #execute}(전역 스레드)로 넘기므로 늘 비어 보인다
     * (Paper 도 다음 틱에 비운다).
     */
    public final java.util.Queue<Runnable> processQueue = new org.domi.furnace.compat.nms.NmsProcessQueue(this::execute);

    /** 바닐라 addTickable: 서버가 도는 동안 틱마다 전역 스레드에서 부른다(빼는 길은 바닐라에도 없다). */
    public void addTickable(Runnable tickable) {
        java.util.Objects.requireNonNull(tickable, "tickable");
        org.domi.furnace.api.Furnace.server().scheduler().global().runAtFixedRate(org.domi.furnace.compat.thread.PrimaryThread.marked(tickable), 1, 1);
    }

    /** 바닐라 전용 서버가 넘기는 값: 나가는 접속에 프록시를 쓰지 않는다. */
    public java.net.Proxy getProxy() { return java.net.Proxy.NO_PROXY; }

    /** 바닐라 halt: 서버를 끈다. 끝날 때까지 기다리지 않는다(기다리기를 청해도 — 전역 스레드에서 기다리면 교착). */
    public void halt(boolean waitForServer) { CraftServer.INSTANCE.shutdown(); }

    /** 바닐라 isReady: 서버가 떠서 플러그인이 부를 수 있는 동안은 참. */
    public boolean isReady() { return org.domi.furnace.compat.nms.NmsServerState.running(this); }

    /** 바닐라 wrapRunnable: 지금 틱 번호를 붙인 서버 작업. */
    public TickTask wrapRunnable(Runnable task) { return new TickTask(org.domi.furnace.compat.nms.NmsServerState.tickCount(this), task); }

    /**
     * Paper saveEverything: 접속자와 모든 월드를 저장한다. {@code flush}·{@code force} 는 Furnace 저장이 늘 끝까지 쓰므로 차이가 없고,
     * 저장 안 함(save-off) 월드는 {@code force} 여도 Bukkit 저장 규칙을 따른다. 저장한 월드가 있으면 참.
     */
    public boolean saveEverything(boolean suppressLog, boolean flush, boolean force) {
        CraftServer.INSTANCE.savePlayers();
        var worlds = CraftServer.INSTANCE.getWorlds();
        for (var w : worlds) w.save();
        return !worlds.isEmpty();
    }

    /** Paper safeShutdown: 서버를 끈다(기다리기를 청해도 기다리지 않는다 — {@link #halt}). {@code isRestarting} 이면 다시 시작. */
    public void safeShutdown(boolean waitForShutdown, boolean isRestarting) {
        if (isRestarting) CraftServer.INSTANCE.spigot().restart();
        else halt(waitForShutdown);
    }

    /** 바닐라 buildServerStatus: 서버 목록에 답하는 값(설명·인원·버전·아이콘·서명 채팅 강제)을 지금 값으로 만든다. */
    public net.minecraft.network.protocol.status.ServerStatus buildServerStatus() {
        byte[] png = org.domi.furnace.compat.CompatInternals.get().serverIconPng();
        boolean secureChat = onlineModeNow() && Boolean.parseBoolean(
                org.domi.furnace.compat.CompatInternals.get().serverProperties().getProperty("enforce-secure-profile", "true"));
        return new net.minecraft.network.protocol.status.ServerStatus(
                io.papermc.paper.adventure.PaperAdventure.asVanilla(CraftServer.INSTANCE.motd()),
                java.util.Optional.of(buildPlayerStatus()),
                java.util.Optional.of(new net.minecraft.network.protocol.status.ServerStatus.Version(getServerVersion(), CraftServer.INSTANCE.getUnsafe().getProtocolVersion())),
                png == null ? java.util.Optional.empty() : java.util.Optional.of(new net.minecraft.network.protocol.status.ServerStatus.Favicon(png)),
                secureChat);
    }

    private boolean onlineModeNow() { return org.domi.furnace.compat.nms.NmsServerState.onlineMode(this); }

    /** 바닐라 getStatus: 서버 목록 답. Furnace 는 부를 때마다 새로 만든다. */
    public net.minecraft.network.protocol.status.ServerStatus getStatus() { return buildServerStatus(); }

    /** 바닐라 invalidateStatus: 다음 답에서 새로 만들게 한다 — 늘 새로 만들므로 할 일이 없다. */
    public void invalidateStatus() {}

    /** 바닐라 buildPlayerStatus: 인원과 표본 최대 12명(목록 노출을 끈 사람은 이름 없는 프로필). */
    private net.minecraft.network.protocol.status.ServerStatus.Players buildPlayerStatus() {
        var online = getPlayerList().getPlayers();
        List<net.minecraft.server.players.NameAndId> sample = new ArrayList<>();
        if (!Boolean.parseBoolean(org.domi.furnace.compat.CompatInternals.get().serverProperties().getProperty("hide-online-players", "false"))) {
            List<net.minecraft.server.level.ServerPlayer> shuffled = new ArrayList<>(online);
            java.util.Collections.shuffle(shuffled);
            for (var p : shuffled.subList(0, Math.min(12, shuffled.size()))) {
                sample.add(p.getBukkitEntity().isAllowingServerListings() ? new net.minecraft.server.players.NameAndId(p.getGameProfile().id(), p.getGameProfile().name())
                        : new net.minecraft.server.players.NameAndId(new java.util.UUID(0L, 0L), "Anonymous Player"));
            }
        }
        return new net.minecraft.network.protocol.status.ServerStatus.Players(getMaxPlayers(), online.size(), sample);
    }

    /** 바닐라 executeIfPossible: {@link #execute} 와 같다(꺼지는 중이면 그 실행기가 거절한다). */
    public void executeIfPossible(Runnable task) { execute(task); }

    /** 접속자 목록(2번 묶음). */
    public net.minecraft.server.players.PlayerList getPlayerList() { return DedicatedServer.INSTANCE.getPlayerList(); }

    /**
     * Paper 1.21.1: {@code TickThread.isTickThread()} — 서버 틱을 도는 스레드면 참. Furnace 에서는 전역·region 스레드({@code FurnaceScheduler#isTickThread})와
     * 호환 계층이 Bukkit 주 스레드로 표시한 구간(동기 작업·명령·이벤트)이다. Bukkit {@code isPrimaryThread} 보다 넓다(region 스레드도 참 — Paper·Folia 와 같다).
     * 2026-11-20 결정 D2-1(docs/user-todo/entries/2026-11-20-nms-shim-batch2.md).
     */
    public boolean isSameThread() {
        if (org.domi.furnace.compat.thread.PrimaryThread.isPrimary()) return true;
        try {
            return org.domi.furnace.api.Furnace.server().scheduler().isTickThread();
        } catch (IllegalStateException notRunning) {
            return false;
        }
    }

    /** 바닐라와 같다: 서버 콘솔은 성공·실패 출력을 모두 받는다. 관리자 알림 여부({@code shouldInformAdmins})는 전용 서버가 정한다. */
    @Override
    public boolean acceptsSuccess() { return true; }

    @Override
    public boolean acceptsFailure() { return true; }

    @Override
    public abstract boolean shouldInformAdmins();

    @Override
    public void reportChunkLoadFailure(Throwable error, net.minecraft.world.level.chunk.storage.RegionStorageInfo info, net.minecraft.world.level.ChunkPos pos) {
        CHUNK_IO_LOG.log(System.Logger.Level.WARNING, "Failed to load chunk " + pos + " in " + info.level() + "/" + info.type(), error);
    }

    @Override
    public void reportChunkSaveFailure(Throwable error, net.minecraft.world.level.chunk.storage.RegionStorageInfo info, net.minecraft.world.level.ChunkPos pos) {
        CHUNK_IO_LOG.log(System.Logger.Level.WARNING, "Failed to save chunk " + pos + " in " + info.level() + "/" + info.type(), error);
    }

    /** 바닐라 CommandSource: 콘솔에 한 줄(서버 콘솔 보내는 곳으로 — 색·번역은 콘솔과 같다). */
    @Override
    public void sendSystemMessage(net.minecraft.network.chat.Component message) {
        org.domi.furnace.api.Furnace.server().console().sendMessage(net.minecraft.network.chat.Component.furnace(message));
    }

    /** 바닐라 createCommandSourceStack: 서버 콘솔 출처(이름·표시 "Server", 권한 4, 오버월드 월드 스폰 칸 아래 모서리, 시선 영) — 콘솔 보낸이 출처가 그 값들을 준다. */
    public net.minecraft.commands.CommandSourceStack createCommandSourceStack() {
        return net.minecraft.commands.CommandSourceStack.furnaceOf(CraftServer.INSTANCE.getConsoleSender());
    }

    /** Paper reloadResources(이름들): 플러그인이 부른 다시 읽기. */
    public java.util.concurrent.CompletableFuture<Void> reloadResources(java.util.Collection<String> dataPacks) {
        return reloadResources(dataPacks, io.papermc.paper.event.server.ServerResourcesReloadedEvent.Cause.PLUGIN);
    }

    /**
     * 바닐라·Paper reloadResources: 이 순서의 팩으로 서버가 데이터를 다시 읽는다(새 데이터·명령 트리 적용, 그 뒤 ServerResourcesReloadedEvent).
     * 모두 끝나면 완료된다. 읽기가 실패하면 바닐라처럼 옛 데이터·옛 선택이 그대로고 future 가 실패로 끝난다.
     */
    public java.util.concurrent.CompletableFuture<Void> reloadResources(java.util.Collection<String> dataPacks,
                                                                         io.papermc.paper.event.server.ServerResourcesReloadedEvent.Cause cause) {
        return org.domi.furnace.compat.CompatInternals.get().reloadDataPacks(java.util.List.copyOf(dataPacks),
                cause == io.papermc.paper.event.server.ServerResourcesReloadedEvent.Cause.PLUGIN);
    }

    /** 바닐라 getScoreboard: 서버 주 점수판에 잇는 점수판(같은 서버 점수판이면 같은 객체). */
    public net.minecraft.server.ServerScoreboard getScoreboard() { return org.domi.furnace.compat.nms.NmsLinkedScoreboard.main(); }

    /** CraftBukkit 이 더한 정적 입구: 지금 서버. */
    public static MinecraftServer getServer() { return DedicatedServer.INSTANCE; }

    private final net.minecraft.server.network.ServerConnectionListener connection = new net.minecraft.server.network.ServerConnectionListener();

    /**
     * 서버 접속 수신(패킷 라이브러리가 소켓 채널 목록을 읽는 자리).
     */
    public net.minecraft.server.network.ServerConnectionListener getConnection() {
        org.domi.furnace.compat.nms.ServerChannels.install();   // 이 객체는 하나뿐이고 서버는 새로 뜰 수 있다(시험) — 지금 서버에 건다
        return connection;
    }

    /** 바닐라 서버 버전 이름(1.21.1). */
    public String getServerVersion() { return CraftServer.INSTANCE.getMinecraftVersion(); }

    /** 서버 레지스트리 묶음(H7b). Component·데이터 컴포넌트 직렬화 인자로만 쓰인다 — 레지스트리 내용은 내보내지 않는다. */
    public net.minecraft.core.RegistryAccess.Frozen registryAccess() { return net.minecraft.core.RegistryAccess.SERVER; }

    private static final net.minecraft.core.LayeredRegistryAccess<RegistryLayer> LAYERED = net.minecraft.core.LayeredRegistryAccess.furnaceServer();

    /** 바닐라: 층으로 쌓은 서버 레지스트리({@code compositeAccess()} 가 {@link #registryAccess()} 와 같은 묶음). */
    public net.minecraft.core.LayeredRegistryAccess<RegistryLayer> registries() { return LAYERED; }

    private static volatile net.minecraft.server.ReloadableServerRegistries.Holder reloadable;   // 처음 부를 때(축소 빌드의 틀 생성자는 던지므로 클래스 초기화에 두지 않는다)

    /** 바닐라: 리로드 결과의 전리품 층 손잡이. 서버 묶음이 데이터 팩 리로드를 따라가므로({@code NmsLootRegistries}) 손잡이 하나로 늘 지금 값을 본다. */
    public net.minecraft.server.ReloadableServerRegistries.Holder reloadableRegistries() {
        var h = reloadable;
        if (h == null) reloadable = h = new net.minecraft.server.ReloadableServerRegistries.Holder(net.minecraft.core.RegistryAccess.SERVER);
        return h;
    }

    /**
     * 바닐라 getCommands: 서버 명령 관리자. 디스패처는 서버 명령 트리를 비추는 거울이라 {@code getDispatcher().register(…)} 한 명령이 실제로 실행·자동완성된다
     * ({@link org.domi.furnace.compat.nms.NmsCommands}).
     */
    public net.minecraft.commands.Commands getCommands() { return org.domi.furnace.compat.nms.NmsCommands.commands(); }

    /** 바닐라 getStructureManager: 서버의 구조물 템플릿 관리자(T-211 2단계). */
    public net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager getStructureManager() {
        return net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager.of();
    }

    /**
     * 바닐라 getWorldPath: 서버 월드 폴더(기본 월드의 폴더 — Bukkit {@code level-name}) 안의 자원 경로. {@code ROOT} 는 폴더 자신("." 을 붙인 경로, 바닐라와 같다).
     * 플러그인 onLoad 때도 된다(Paper 는 월드보다 먼저 폴더를 연다).
     */
    public java.nio.file.Path getWorldPath(net.minecraft.world.level.storage.LevelResource resource) {
        return CraftServer.INSTANCE.furnaceMainWorld().getWorldFolder().toPath().resolve(resource.getId());
    }

    public int getPlayerCount() { return CraftServer.INSTANCE.getOnlinePlayers().size(); }

    public int getMaxPlayers() { return CraftServer.INSTANCE.getMaxPlayers(); }

    /** 바닐라: 혼자 하기 주인 프로필이 있는가 — 전용 서버는 없다. */
    public boolean isSingleplayer() { return false; }

    /** 바닐라: 기본은 거짓, 전용 서버는 server.properties 의 debug 값. */
    public boolean isDebugging() { return false; }

    /** 바닐라: 잠수 시간(분, 0 = 끔) — Furnace 서버의 server.properties 값. */
    public int getPlayerIdleTimeout() { return CraftServer.INSTANCE.getIdleTimeout(); }

    /** 바닐라 전용 서버: 잠수 시간을 바꾸고 server.properties 에 저장(Bukkit setIdleTimeout 과 같은 길). */
    public void setPlayerIdleTimeout(int minutes) { CraftServer.INSTANCE.setIdleTimeout(minutes); }

    /** 바닐라 1.21.9: 허용 목록 사용 여부는 서버가 쥔다(PlayerList 에서 옮겨 옴). */
    public boolean isUsingWhitelist() { return CraftServer.INSTANCE.hasWhitelist(); }

    /** Paper: WhitelistToggleEvent 를 내고(결과는 안 본다) 켜고 끈 뒤 저장한다 — Bukkit setWhitelist 와 같은 길. */
    public void setUsingWhitelist(boolean value) { CraftServer.INSTANCE.setWhitelist(value); }

    private volatile net.minecraft.util.debug.ServerDebugSubscribers debugSubscribersView;

    /** 바닐라 1.21.9: 디버그 구독 목록 — 서버의 구독은 서버 쪽이 다루고, 여기는 아무도 구독하지 않은 빈 목록이다(늦게 만든다). */
    public net.minecraft.util.debug.ServerDebugSubscribers debugSubscribers() {
        var v = debugSubscribersView;
        if (v == null) debugSubscribersView = v = new net.minecraft.util.debug.ServerDebugSubscribers(this);
        return v;
    }

    public String getMotd() { return CraftServer.INSTANCE.getMotd(); }

    private volatile net.minecraft.server.players.UserNameToIdResolver profileCache;

    /** services.nameToIdCache: 서버 사용자 캐시(usercache.json)를 비추는 캐시 — 서버마다 하나(늦게 만든다: 부모 생성자가 Paper 몸통이다). */
    public net.minecraft.server.players.UserNameToIdResolver furnaceProfileCache() {
        var c = profileCache;
        if (c == null) {
            synchronized (this) {
                if ((c = profileCache) == null) {
                    profileCache = c = new org.domi.furnace.compat.nms.NmsProfileCache(new java.io.File(CraftServer.INSTANCE.getWorldContainer(), "usercache.json"));
                }
            }
        }
        return c;
    }

    private record FurnaceFuels(Object data, net.minecraft.world.level.block.entity.FuelValues values) {}

    private volatile FurnaceFuels furnaceFuels;

    /** 바닐라 fuelValues: 연료 표. 태그로 짜므로 데이터 팩을 다시 읽을 때마다(바닐라와 같다) 처음 물을 때 한 번 짠다. */
    public net.minecraft.world.level.block.entity.FuelValues fuelValues() {
        Object data = org.domi.furnace.compat.CompatInternals.get().dataResources();
        var f = furnaceFuels;
        if (f == null || f.data() != data) {
            furnaceFuels = f = new FurnaceFuels(data, net.minecraft.world.level.block.entity.FuelValues.vanillaBurnTimes(registryAccess(), net.minecraft.world.level.Level.furnaceEnabledFeatures()));
        }
        return f.values();
    }

    /** 호환 모듈 전용 — fuelValues 필드 쓰기. 서버의 연료 판정도 받은 표를 쓴다. */
    public void furnaceSetFuelValues(net.minecraft.world.level.block.entity.FuelValues values) {
        var internals = org.domi.furnace.compat.CompatInternals.get();
        java.util.Map<Integer, Integer> ticks = new java.util.HashMap<>();
        for (net.minecraft.world.item.Item item : values.fuelItems()) {
            ticks.put(net.minecraft.world.item.Item.getId(item), values.burnDuration(new net.minecraft.world.item.ItemStack(item)));
        }
        internals.fuelTable(ticks);
        furnaceFuels = new FurnaceFuels(internals.dataResources(), values);
    }

    /** 바닐라 isTimeProfilerRunning: /debug start 가 요청됐거나 진행 중인가. */
    public boolean isTimeProfilerRunning() { return org.domi.furnace.compat.CompatInternals.get().timeProfilerRunning(); }

    /** 바닐라 startTimeProfiler: /debug start 와 같은 상태다(다음 틱부터 잰다). */
    public void startTimeProfiler() { org.domi.furnace.compat.CompatInternals.get().startTimeProfiler(); }

    /** 바닐라 stopTimeProfiler: 돌고 있지 않으면 빈 결과. */
    public net.minecraft.util.profiling.ProfileResults stopTimeProfiler() { return org.domi.furnace.compat.nms.NmsServerProfiler.stopTimeProfiler(); }

    /** 바닐라 startRecordingMetrics: /perf 와 같은 기록기. Paper 는 다음 틱부터지만 여기서는 바로 기록 중이 된다. */
    public void startRecordingMetrics(java.util.function.Consumer<net.minecraft.util.profiling.ProfileResults> stopped,
                                      java.util.function.Consumer<java.nio.file.Path> finished) {
        org.domi.furnace.compat.nms.NmsServerProfiler.startRecording(stopped, finished);
    }

    public void stopRecordingMetrics() { org.domi.furnace.compat.CompatInternals.get().stopRecordingMetrics(); }

    public void finishRecordingMetrics() { org.domi.furnace.compat.CompatInternals.get().finishRecordingMetrics(); }

    public void cancelRecordingMetrics() { org.domi.furnace.compat.CompatInternals.get().cancelRecordingMetrics(); }

    /** 바닐라 onTickRateChanged: 자동 저장까지 남은 틱이 새 간격보다 크면 줄인다. Paper 처럼 이 수는 저장 시각을 정하지 않는다. */
    public void onTickRateChanged() { org.domi.furnace.compat.nms.NmsServerFields.onTickRateChanged(this); }

    /** 바닐라 isRecordingMetrics: /perf start 기록이 진행 중인가. */
    public boolean isRecordingMetrics() { return org.domi.furnace.compat.CompatInternals.get().recordingMetrics(); }

    /** Moonrise: 틱 사이에 청크 일을 조금 돌본다. 이 서버의 청크 일은 제 스레드들이 쉬지 않고 하므로 여기서 할 것이 없다. */
    public final void moonrise$executeMidTickTasks() {}

    /** 그 차원 키의 월드(없으면 null). */
    public net.minecraft.server.level.ServerLevel getLevel(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> key) {
        for (ServerLevel l : getAllLevels()) if (l.dimension() == key) return l;
        return null;
    }

    /**
     * 바닐라 getWorldData: 서버의 월드 데이터(level.dat 윗면). 서버 월드의 것은 기본 월드에서 그때그때 읽는 {@link net.minecraft.world.level.storage.PrimaryLevelData} —
     * Paper 는 월드를 만들기 전에 level.dat 을 읽어 두므로 플러그인 onLoad 때도 된다(CommandAPI 가 그때 명령 문맥을 만든다).
     */
    public net.minecraft.world.level.storage.WorldData getWorldData() {
        return CraftServer.INSTANCE.furnaceMainWorld().getHandle().serverLevelData;
    }

    /** 오버월드. */
    public net.minecraft.server.level.ServerLevel overworld() { return getLevel(net.minecraft.world.level.Level.OVERWORLD); }

    /** 불러온 월드의 차원 키. */
    public java.util.Set<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>> levelKeys() {
        java.util.Set<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>> out = new java.util.LinkedHashSet<>();
        for (ServerLevel l : getAllLevels()) out.add(l.dimension());
        return out;
    }

    /** 불러온 월드 전부의 shim. */
    public Iterable<ServerLevel> getAllLevels() {
        List<ServerLevel> out = new ArrayList<>();
        for (var w : CraftServer.INSTANCE.getWorlds()) out.add(((CraftWorld) w).getHandle());
        return out;
    }

    // 정적 필드가 모두 정해진 뒤 서버 인스턴스를 만든다(SERVER 가 차도록). DedicatedServer 가 먼저 초기화 중이면 그쪽 생성자가 채운다
    static {
        if (SERVER == null) SERVER = DedicatedServer.INSTANCE;   // DedicatedServer 가 먼저 초기화 중이면 아직 null — 그 생성자가 채운다
    }
}

// Netty ServerBootstrap으로 프로토콜 파이프라인을 세워 접속을 수락하는 네트워크 서버
package org.domi.furnace.server.net;

import org.domi.furnace.api.GameVersion;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import java.net.InetSocketAddress;
import org.domi.furnace.api.sched.FurnaceScheduler;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.FrameDecoder;
import org.domi.furnace.server.net.io.FrameEncoder;
import org.domi.furnace.server.entity.EntityIdAllocator;
import org.domi.furnace.server.world.World;
import org.domi.furnace.server.i18n.Lang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@VanillaPort("net.minecraft.server.network.ServerConnectionListener")
public final class NetworkServer {

    private static final Logger log = LoggerFactory.getLogger(NetworkServer.class);

    private final int port;
    private final int compressionThreshold;
    private final String serverName;
    private final FurnaceScheduler scheduler;
    private final World world;
    private final EntityIdAllocator idAllocator;

    private volatile int readTimeoutSeconds = -1;   // 기본은 ConnectionLimits(바닐라 ReadTimeoutHandler(30)와 같다). 테스트가 덮어쓴다
    private final io.netty.channel.group.ChannelGroup allChannels =
            new io.netty.channel.group.DefaultChannelGroup(io.netty.util.concurrent.GlobalEventExecutor.INSTANCE);

    private volatile boolean useNativeTransport = true;   // server.properties use-native-transport(바닐라 기본 true)

    /** start() 전에: epoll 을 쓸 수 있으면 쓸지(바닐라 ServerConnectionListener.startTcpServerListener 와 같은 선택). */
    public void useNativeTransport(boolean v) { this.useNativeTransport = v; }

    private volatile boolean useIoUring = false;   // furnace.properties io-uring (기본 꺼짐)

    /** start() 전에: io_uring 을 쓸 수 있으면 쓸지(기본 꺼짐). 쓸 수 없으면 경고하고 epoll/NIO 로 되돌아간다. */
    public void useIoUring(boolean v) { this.useIoUring = v; }

    /** 마지막 start() 가 고른 전송 방식("io_uring"·"epoll"·"nio"). */
    public String transportName() { return transportName; }

    private volatile String transportName = "nio";

    /** 테스트용: start() 전에 읽기 타임아웃(초)을 바꾼다. */
    void readTimeoutSeconds(int seconds) { this.readTimeoutSeconds = seconds; }

    private final java.util.concurrent.atomic.AtomicBoolean proxyWarned = new java.util.concurrent.atomic.AtomicBoolean();
    private EventLoopGroup bossGroup;
    private EventLoopGroup workerGroup;
    private final ServerLoginContext loginContext;
    private Channel channel;

    public NetworkServer(int port, int compressionThreshold, String serverName,
                         FurnaceScheduler scheduler, World world, EntityIdAllocator idAllocator) {
        this(port, compressionThreshold, ServerLoginContext.offline(serverName), scheduler, world, idAllocator);
    }

    public NetworkServer(int port, int compressionThreshold, ServerLoginContext loginContext,
                         FurnaceScheduler scheduler, World world, EntityIdAllocator idAllocator) {
        this.loginContext = loginContext;
        String serverName = loginContext.motd;
        this.port = port;
        this.compressionThreshold = compressionThreshold;
        this.serverName = serverName;
        this.scheduler = scheduler;
        this.world = world;
        this.idAllocator = idAllocator;
        // 소켓을 열기 전부터 받는다: Geyser 는 켜질 때(start 전) 자기 채널로 한 번 접속해 본다
        if (loginContext.core != null) loginContext.core.channelAcceptor((ch, remote) -> {
            ch.attr(WireAccess.ADOPTED_REMOTE).set(remote);
            configure(ch, true);
        });
    }

    /** 이 주소에만 묶는다(null = 모든 주소, 기본). 시험 서버는 127.0.0.1 — start 전에 부른다. */
    private String bindHost;

    public NetworkServer bindHost(String host) {
        this.bindHost = host;
        return this;
    }

    /** 이 환경에서 io_uring 을 쓸 수 있는지(네이티브 로드 실패·커널 미지원이면 false). */
    public static boolean ioUringAvailable() {
        try {
            return io.netty.incubator.channel.uring.IOUring.isAvailable();
        } catch (Throwable t) {   // 네이티브 클래스가 아예 없을 때(NoClassDefFoundError 등)
            return false;
        }
    }

    static String ioUringUnavailableReason() {
        try {
            Throwable c = io.netty.incubator.channel.uring.IOUring.unavailabilityCause();
            return c == null ? Lang.t("net.unknown") : String.valueOf(c.getMessage() != null ? c.getMessage() : c);
        } catch (Throwable t) {
            return t.toString();
        }
    }

    /**
     * 플러그인이 만든 플레이어를 소켓 없는 통로로 접속시킨다(Paper {@code PlayerList#placeNewPlayer}). 틱 스레드(전역·region)에서 부르면 돌아올 때 접속 이벤트와
     * 접속자 목록까지 끝나 있고(약속도 이미 이루어져 있다), 그 밖의 스레드는 전역 스레드에 맡기고 기다린 뒤 돌려받는다. 월드 편입은 곧 뒤따른다.
     * 앞 사람을 내보내야 하는 때처럼 부른 자리에서 못 끝내면 약속이 나중에 이루어진다 — 틱 스레드는 기다리지 않는다. 종료 때는 보통 접속처럼 내보낸다.
     */
    public java.util.concurrent.CompletableFuture<Void> placeDriven(org.domi.furnace.server.entity.DrivenPlayer player) {
        if (loginContext.core != null && !org.domi.furnace.server.sched.GlobalThread.isGlobalThread()
                && !org.domi.furnace.server.world.Regionizer.isRegionWorkerThread()) {
            try {
                return loginContext.core.scheduler().global().submit(() -> placeDriven(player)).get();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return java.util.concurrent.CompletableFuture.failedFuture(e);
            } catch (java.util.concurrent.ExecutionException e) {
                if (e.getCause() instanceof RuntimeException r) throw r;   // 틱 스레드에서 부른 것처럼 그대로 던진다
                return java.util.concurrent.CompletableFuture.failedFuture(e.getCause());
            } catch (java.util.concurrent.RejectedExecutionException e) {
                return java.util.concurrent.CompletableFuture.failedFuture(e);
            }
        }
        var entered = new java.util.concurrent.CompletableFuture<Void>();
        ConnectionHandler handler = new ConnectionHandler(loginContext, compressionThreshold, scheduler, world, idAllocator);
        handler.prepareDriven(player, entered);
        DrivenChannel ch = new DrivenChannel();
        player.attach(ch);
        ch.pipeline().addLast("handler", handler);
        allChannels.add(ch);
        var registered = workerGroup.register(ch).awaitUninterruptibly();   // 이벤트 루프는 전역·region 스레드를 기다리지 않는다
        if (!registered.isSuccess()) {
            entered.completeExceptionally(registered.cause());
            return entered;
        }
        try {
            var ctx = ch.pipeline().context(handler);
            if (!handler.enterDrivenHere(ctx)) ch.eventLoop().execute(() -> {
                try {
                    handler.enterDriven(ctx);
                } catch (Throwable t) {
                    entered.completeExceptionally(t);
                    ch.close();
                }
            });
        } catch (Throwable t) {
            entered.completeExceptionally(t);
            ch.close();
        }
        return entered;
    }

    /** 새 접속의 처리기를 단다. {@code adopted} 면 플러그인이 만든 채널이다(PROXY 헤더가 없다). */
    private void configure(io.netty.channel.Channel ch, boolean adopted) {
        allChannels.add(ch);
        ConnectionLimits limits = loginContext.limits();
        if (limits.proxyProtocol() && !adopted) {
            // PROXY 헤더는 연결의 첫 바이트들 — 다른 어떤 핸들러보다 앞에서 읽는다.
            ch.pipeline().addLast("haproxySniffer", new ProxyProtocolHandler.Sniffer(proxyWarned))
                    .addLast("haproxyDecoder", new io.netty.handler.codec.haproxy.HAProxyMessageDecoder())
                    .addLast("haproxyHandler", new ProxyProtocolHandler(limits, proxyWarned, loginContext.logIps));
        }
        ch.pipeline()
                .addLast("readTimeout", new io.netty.handler.timeout.ReadTimeoutHandler(
                        readTimeoutSeconds > 0 ? readTimeoutSeconds : limits.readTimeoutSeconds()))
                .addLast("writabilityGuard", new WritabilityGuard(loginContext.logIps))
                .addLast("legacyPing", new LegacyPingHandler(loginContext.motd, loginContext.maxPlayers, GameVersion.MINECRAFT,
                        () -> (int) world.onlinePlayers().stream().filter(p -> !p.isDisconnected()).count()))
                .addLast("frameDecoder", new FrameDecoder())
                .addLast("frameEncoder", new FrameEncoder())
                .addLast("handler",
                        new ConnectionHandler(loginContext, compressionThreshold,
                                scheduler, world, idAllocator));
        ChannelHooks hook = loginContext.core == null ? null : loginContext.core.channelHooks();
        if (hook != null) hook.opened(ch);   // 플러그인이 접속 통로에 끼어들 때만 — 핸드셰이크를 읽기 전
    }

    /** 자동일 때 네트워크 스레드의 상한. */
    static final int AUTO_IO_THREADS_MAX = 8;

    /**
     * 네트워크 스레드 수. 적은 값이 있으면 그대로, 0(자동)이면 코어 × 2(Netty 기본)이되 {@link #AUTO_IO_THREADS_MAX} 까지만.
     * 500명이 모여도 네트워크 스레드가 쓰는 시간은 모두 합쳐 코어 하나쯤이라(32코어에서 잼) 더 늘려도 할 일이 없고, 많을수록 자주 자고 있어
     * region 스레드가 깨우는 값만 는다({@link LoopWakes}).
     */
    static int ioThreads(int configured, int cores) {
        return configured > 0 ? configured : Math.min(Math.max(1, cores) * 2, AUTO_IO_THREADS_MAX);
    }

    /** 서버 기동. 실제 바인딩된 포트 반환(port=0이면 OS 배정 포트). */
    public int start() {
        org.domi.furnace.server.net.io.SharedChunkFrames.precompressThreshold(compressionThreshold);   // 청크 풀에서 본문을 미리 압축(M12)
        // io-uring=true 면 io_uring 이 우선. 못 쓰면 바닐라와 같은 선택: Epoll.isAvailable() && use-native-transport 면 epoll, 아니면 NIO
        boolean uring = false;
        if (useIoUring) {
            uring = ioUringAvailable();
            if (!uring) log.warn(Lang.t("net.io-uring-unavailable", ioUringUnavailableReason()));
        }
        int ioThreads = ioThreads(org.domi.furnace.server.config.PaperSettings.current().nettyThreads(), Runtime.getRuntime().availableProcessors());
        boolean epoll = !uring && useNativeTransport && io.netty.channel.epoll.Epoll.isAvailable();
        Class<? extends io.netty.channel.ServerChannel> channelType;
        if (uring) {
            bossGroup = new io.netty.incubator.channel.uring.IOUringEventLoopGroup(1);
            workerGroup = new io.netty.incubator.channel.uring.IOUringEventLoopGroup(ioThreads);
            channelType = io.netty.incubator.channel.uring.IOUringServerSocketChannel.class;
            transportName = "io_uring";
            log.info("Using io_uring channel type");
        } else if (epoll) {
            bossGroup = new io.netty.channel.epoll.EpollEventLoopGroup(1);
            workerGroup = new io.netty.channel.epoll.EpollEventLoopGroup(ioThreads);
            channelType = io.netty.channel.epoll.EpollServerSocketChannel.class;
            transportName = "epoll";
            log.info("Using epoll channel type");
        } else {
            bossGroup = new NioEventLoopGroup(1);
            workerGroup = new NioEventLoopGroup(ioThreads);
            channelType = NioServerSocketChannel.class;
            transportName = "nio";
            log.info("Using default channel type");
        }
        if (loginContext.limits().proxyProtocol()) {
            log.warn(Lang.t(loginContext.limits().proxyTrusted().isEmpty() ? "net.proxy-protocol-on-open" : "net.proxy-protocol-on"));
        }
        ServerBootstrap b = new ServerBootstrap();
        b.group(bossGroup, workerGroup)
                .channel(channelType)
                .childOption(ChannelOption.TCP_NODELAY, true)
                .childOption(ChannelOption.WRITE_BUFFER_WATER_MARK,
                        new io.netty.channel.WriteBufferWaterMark(512 * 1024, 2 * 1024 * 1024))
                .childHandler(new ChannelInitializer<io.netty.channel.Channel>() {
                    @Override
                    protected void initChannel(io.netty.channel.Channel ch) { configure(ch, false); }
                });
        try {
            channel = (bindHost != null ? b.bind(bindHost, port) : b.bind(port)).syncUninterruptibly().channel();
        } catch (Throwable e) {   // 체크 예외(BindException)도 sneaky throw로 오므로 RuntimeException만 잡으면 안 된다
            // bind 실패(포트 점유 등) 시 non-daemon 이벤트루프 스레드가 JVM을 붙잡지 않게 정리.
            workerGroup.shutdownGracefully();
            bossGroup.shutdownGracefully();
            throw e;
        }
        int boundPort = ((InetSocketAddress) channel.localAddress()).getPort();
        log.debug("Network server listening on port {} (compression threshold {})", boundPort, compressionThreshold);
        return boundPort;
    }

    public void stop() {
        org.domi.furnace.server.net.io.SharedChunkFrames.clearPrecompressThreshold(compressionThreshold);   // 다른 서버가 넣은 값은 건드리지 않는다
        if (loginContext.core != null) loginContext.core.channelAcceptor(null);
        if (channel != null) channel.close().syncUninterruptibly();
        // 접속 중인 연결에는 사유를 알리고 닫는다(예전엔 사유 없이 끊겨 클라가 "Connection lost"만 봤다).
        for (Channel c : allChannels) {
            ConnectionHandler h = c.pipeline().get(ConnectionHandler.class);
            if (h != null) h.kickForShutdown(); else c.close();
        }
        allChannels.newCloseFuture().awaitUninterruptibly(3000);
        // 연결 이벤트 루프가 끝날 때까지 기다린다: 닫힌 연결의 channelInactive(퇴장 처리·저장 작업 넣기)는 close future 뒤에 돈다.
        // 다음 단계(FLUSH_WORLDS 저장 기준점)가 그 작업보다 먼저 서지 않게(A03-01·A04).
        if (workerGroup != null) workerGroup.shutdownGracefully(100, 5_000, java.util.concurrent.TimeUnit.MILLISECONDS).awaitUninterruptibly(6_000);
        if (bossGroup != null) bossGroup.shutdownGracefully();
        log.debug("Network server stopped");
    }
}

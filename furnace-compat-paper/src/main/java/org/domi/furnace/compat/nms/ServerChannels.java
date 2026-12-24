package org.domi.furnace.compat.nms;

import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.DefaultChannelId;
import io.netty.channel.EventLoop;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.concurrent.GlobalEventExecutor;
import io.netty.util.internal.logging.InternalLoggerFactory;
import io.papermc.paper.network.ChannelInitializeListenerHolder;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import net.minecraft.network.Connection;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerLoginPacketListenerImpl;
import org.domi.furnace.api.internal.ChannelHook;
import org.domi.furnace.compat.CompatInternals;

/**
 * 플러그인이 새 접속의 통로에 끼어드는 자리. Paper 에서 쓰는 두 길을 모두 받는다.
 * <ul>
 *   <li>{@link ChannelInitializeListenerHolder} 에 등록(ViaVersion 등)</li>
 *   <li>{@code ServerConnectionListener.channels} 의 서버 소켓 채널에 처리기를 달거나 접속 받는 처리기의 {@code childHandler} 를 바꿔 끼움(packetevents 등)</li>
 * </ul>
 * 끼어든 플러그인이 있을 때 들어온 접속에만 가상 채널을 만들어({@link WireLink}) 바닐라 서버와 같은 순서로 이 길들을 지나게 한다. 없으면 접속마다 이
 * 검사 하나뿐이고 패킷에는 아무것도 더하지 않는다.
 */
public final class ServerChannels {

    private ServerChannels() {}

    /** 바닐라 서버 소켓 채널 자리의 가상 채널. 플러그인이 {@code channelRead(새 접속 채널)} 을 가로챈다. */
    private static final class Listening extends EmbeddedChannel {
        private final EventLoop immediate;

        Listening(ChannelHandler acceptor) {
            super(DefaultChannelId.newInstance(), acceptor);
            EventLoop own = super.eventLoop();
            immediate = (EventLoop) Proxy.newProxyInstance(EventLoop.class.getClassLoader(), new Class<?>[] {EventLoop.class}, (self, m, args) -> onLoop(own, self, m, args));
        }

        /** 접속 받는 스레드가 따로 없다 — 플러그인이 이벤트 루프에 올린 일(ProtocolLib 은 이렇게 처리기를 단다)은 올린 스레드가 차례로 바로 한다. */
        @Override
        public EventLoop eventLoop() {
            EventLoop e = immediate;
            return e != null ? e : super.eventLoop();   // 상위 생성자가 등록하는 동안에는 아직 없다
        }

        private Object onLoop(EventLoop own, Object self, Method m, Object[] args) throws Throwable {
            try {
                switch (m.getName()) {
                    case "next": return self;
                    case "equals": return self == args[0];
                    case "schedule", "scheduleAtFixedRate", "scheduleWithFixedDelay": return m.invoke(GlobalEventExecutor.INSTANCE, args);   // 진짜 예약기
                    default: break;
                }
                synchronized (this) {
                    Object out = m.invoke(own, args);
                    runPendingTasks();
                    try {
                        checkException();
                    } catch (Throwable t) {   // netty 이벤트 루프처럼 적고 넘어간다
                        InternalLoggerFactory.getInstance(ServerChannels.class).warn("A task raised an exception.", t);
                    }
                    return out;
                }
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
        }

        @Override
        protected SocketAddress localAddress0() { return bound(); }

        @Override
        protected SocketAddress remoteAddress0() { return null; }
    }

    /**
     * netty 의 {@code ServerBootstrap$ServerBootstrapAcceptor} 자리(같은 처리기 이름·{@code childHandler} 필드 — 옛 방식 플러그인은 이 필드를 갈아 끼운다):
     * 새 접속 채널에 {@code childHandler} 를 달고 등록한다.
     */
    private static final class Acceptor extends ChannelInboundHandlerAdapter {
        private volatile ChannelHandler childHandler = ORIGINAL;

        @Override
        public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
            VirtualChannel child = (VirtualChannel) msg;
            child.pipeline().addLast(childHandler);
            child.register();
        }

        @Override
        public boolean isSharable() { return true; }
    }

    /** 바닐라 접속 초기화: 처리기를 바닐라 이름으로 달고 Paper 리스너를 부른다. */
    @ChannelHandler.Sharable
    private static final class Child extends ChannelInitializer<Channel> {
        @Override
        protected void initChannel(Channel channel) {
            if (!(channel instanceof VirtualChannel virtual)) {
                adopt(channel);
                return;
            }
            virtual.wire().connection().compatConfigure();
            ChannelInitializeListenerHolder.callListeners(channel);
        }

        @Override
        public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) throws Exception {
            if (ctx.channel() instanceof VirtualChannel virtual) virtual.initFailure = cause;
            super.exceptionCaught(ctx, cause);
        }
    }

    /** 바닐라 처리기 이름 자리만 잡는다 — 플러그인이 이름을 보고 앞뒤에 처리기를 단다(Geyser 의 압축 끄개는 {@code "encoder"} 뒤). */
    private static final class Named extends io.netty.channel.ChannelHandlerAdapter {}

    /**
     * 플러그인이 자기가 만든 채널에 바닐라 접속 초기화를 불렀다(Geyser 직접 연결: 프로세스 안 채널, 감싼 채널을 넘긴다). Furnace 의 접속 처리기를 그
     * 채널에 달아 진짜 접속처럼 받는다.
     */
    private static void adopt(Channel channel) {
        io.netty.channel.ChannelPipeline p = channel.pipeline();
        CompatInternals.get().acceptChannel(p.channel(), channel::remoteAddress);
        p.addBefore("frameDecoder", "splitter", new Named());
        for (String name : new String[] {"decoder", "prepender", "encoder", "packet_handler"}) p.addBefore("handler", name, new Named());
    }

    private static final Child ORIGINAL = new Child();
    private static final Acceptor ACCEPTOR = new Acceptor();
    private static final Listening LISTENING = new Listening(null);

    static {
        LISTENING.pipeline().addLast("ServerBootstrap$ServerBootstrapAcceptor#0", ACCEPTOR);
    }

    private static SocketAddress bound() {
        String ip = NmsServerState.localIp(null);
        int port = CompatInternals.get().serverSettings().port();
        return ip == null || ip.isEmpty() ? new InetSocketAddress(port) : new InetSocketAddress(ip, port);
    }

    /** 새 접속을 받는 자리를 서버에 건다. 여러 번 불러도 된다. 서버가 없으면(모양만 보는 시험) 걸 곳이 없다. */
    public static void install() {
        if (org.domi.furnace.api.Furnace.serverOrNull() != null) CompatInternals.get().onChannelOpen(HOOK);
    }

    static final ChannelHook HOOK = new ChannelHook() {
        @Override
        public void opened(Object real) { ServerChannels.opened((Channel) real); }

        @Override
        public void compressed(Object real) {
            WireLink link = WireLink.of(real);
            if (link != null) link.connection().compatWireCompression();
        }

        @Override
        public void entering(Object real, org.domi.furnace.api.entity.Player player) {
            org.domi.furnace.compat.paper.Compat.entered(player);
            WireLink link = anyLink ? WireLink.of(real) : null;
            if (link != null) link.connection().compatEntering(player);
        }
    };

    /** 바닐라 {@code ServerConnectionListener.channels} 에 드는 것. */
    public static ChannelFuture listening() { return LISTENING.newSucceededFuture(); }

    private static volatile boolean anyLink;

    /** 이 플레이어 접속이 열릴 때 만든 연결(없으면 null). */
    public static Connection connectionOf(java.util.function.Supplier<org.domi.furnace.api.entity.Player> player) {
        if (!anyLink) return null;
        org.domi.furnace.api.internal.ConnectionInternals net = CompatInternals.get().connection(player.get());
        WireLink link = net == null ? null : WireLink.of(net.channel());
        return link == null ? null : link.connection();
    }

    /**
     * 로그인 단계 플레이어의 {@code transferCookieConnection}: Paper {@code PlayerList#canPlayerLogin} 이 {@code PlayerLoginEvent} 전에 넣는 로그인 처리기.
     * packetevents 등은 그 이벤트에서 이것으로 접속의 채널을 찾는다. 접속이 없는 플레이어와 껍데기 없는 축소 빌드(처리기 클래스가 틀뿐이다)는 null.
     */
    public static ServerLoginPacketListenerImpl loginListener(org.domi.furnace.api.entity.Player player) {
        if (!NmsShellRefCheck.shellsLoaded()) return null;
        org.domi.furnace.api.internal.ConnectionInternals server = CompatInternals.get().connection(player);
        if (server == null) return null;
        Connection connection = linkNow((Channel) server.channel()).connection();
        // 로그인 단계에 이미 달아 둔 처리기가 있으면 그것 — 바닐라처럼 연결마다 하나다
        if (connection.getPacketListener() instanceof ServerLoginPacketListenerImpl current) return current;
        var info = player.connection();
        var listener = new ServerLoginPacketListenerImpl(MinecraftServer.getServer(), connection,
                info != null && info.isTransferred());
        connection.compatLogin(listener, player.address());
        return listener;
    }

    /** 이 접속의 연결. 열릴 때 끼어든 플러그인이 없어 안 만들었으면 지금 만들어 단다 — 게임에 들어간 뒤에도 같은 채널이다. */
    private static WireLink linkNow(Channel real) {
        synchronized (LISTENING) {
            WireLink link = WireLink.of(real);
            if (link != null) return link;
            link = new WireLink(real);
            VirtualChannel channel = link.connection().compatVirtual();
            channel.loop(null);   // 아직 아무도 모르는 채널이라 부른 스레드에서 다 만든다
            link.connection().compatConfigure();
            try {
                channel.register();
            } catch (Exception e) {
                throw new IllegalStateException(e);   // 플러그인 처리기가 아직 없어 던질 것이 없다
            }
            if (real.pipeline().get("compress") != null) link.connection().compatWireCompression();
            channel.loop(link);
            anyLink = true;
            try {
                link.attach();
            } catch (java.util.NoSuchElementException closed) {
                // 그 사이 접속이 끊겨 처리기들이 빠졌다 — 닫힌 채널로 보인다
            }
            return link;
        }
    }

    /** 플러그인이 새 접속 통로에 끼어들려고 처리기를 달거나 바꿔 두었는가. */
    private static boolean intercepted() {
        if (ACCEPTOR.childHandler != ORIGINAL) return true;
        for (var e : LISTENING.pipeline()) if (e.getValue() != ACCEPTOR) return true;
        return false;
    }

    /** 진짜 접속 채널이 만들어졌다(그 접속의 네트워크 스레드, 아직 아무것도 읽지 않았다). */
    static void opened(Channel real) {
        WireLink link;
        synchronized (LISTENING) {   // 바닐라에서 이 자리는 접속 받는 스레드 하나가 돈다
            if (!intercepted() && ChannelInitializeListenerHolder.getListeners().isEmpty()) return;
            link = new WireLink(real);
            LISTENING.pipeline().fireChannelRead(link.connection().compatVirtual());
        }
        Throwable failure = link.connection().compatVirtual().initFailure;
        if (failure == null) {
            try {
                LISTENING.checkException();
            } catch (Exception e) {
                failure = e;
            }
        }
        if (failure != null || !link.connection().compatVirtual().isRegistered()) {   // 바닐라처럼 초기화하지 못한 접속은 닫는다
            NmsCaller.warnOnceAs("netty", "channel-init", "compat.netty-init-failed", String.valueOf(failure));
            real.close();
            link.connection().disconnected();
            return;
        }
        anyLink = true;
        link.attach();
    }
}

package org.domi.furnace.compat.nms;

import io.netty.channel.ChannelPipeline;
import io.netty.channel.DefaultChannelId;
import io.netty.channel.EventLoop;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import io.netty.util.concurrent.AbstractEventExecutor;
import io.netty.util.concurrent.Future;
import io.netty.util.concurrent.GlobalEventExecutor;
import io.netty.util.concurrent.ImmediateEventExecutor;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.net.SocketAddress;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * 접속 하나의 가상 Netty 채널(ProtocolLib 다리 2b). Furnace 는 접속마다 Netty 파이프라인에 패킷 객체를 흘리지 않으므로(프레임 바이트 처리기뿐),
 * 패킷 라이브러리가 {@code Connection#channel} 을 보고 처리기·이벤트 루프 가로채기를 끼울 수 있도록 바닐라와 같은 모양의 채널을 따로 둔다.
 *
 * <ul>
 *   <li>활성·원격 주소는 접속 상태를 따라간다(접속이 끊기면 비활성). 채널 번호는 접속마다 다르다.</li>
 *   <li>이벤트 루프는 호출 스레드에서 바로 실행한다: {@code execute}·{@code submit}·{@code invokeAll} 은 그 자리에서 돌고, {@code schedule*} 는
 *       Netty 공용 예약기(데몬 스레드)가 시간이 되면 돌리며, {@code inEventLoop} 은 늘 true 다. 바닐라는 보낸 스레드에서 패킷 라이브러리가 먼저 가로채고
 *       나머지를 연결 스레드에 올리지만, Furnace 의 패킷 전달은 이미 스레드 안전·순서 보장이므로 줄 세우지 않는다.</li>
 *   <li><b>스레드 안전</b>: Netty 의 출력 버퍼(unsafe)는 이벤트 루프 한 스레드 전용인데 이 루프는 모든 스레드가 "이벤트 루프 안"이다. 그래서 쓰기는 파이프라인 맨 앞의
 *       끝 처리기({@link Connection} 이 단다)가 끝내고 출력 버퍼·unsafe 에는 닿지 않는다. 처리기들은 상태가 없거나 라이브러리가 스레드 안전을 맡는다.</li>
 * </ul>
 * 접속이 열릴 때 끼어드는 플러그인(ViaVersion 등)이 있으면 채널을 접속과 함께 만들어 패킷 바이트를 흘리고({@link WireLink}), 접속한 뒤에도 같은 채널을 쓴다.
 * 플러그인이 파이프라인에 처리기를 달면 {@link Connection} 이 {@link #loop} 를 걸어 둔다 — 그동안 이벤트 루프는 그 접속의 진짜 네트워크 스레드다
 * (처리기가 바닐라처럼 한 스레드에서, 패킷 순서대로 돈다). {@link #pipeline} 은 처리기가 늘거나 줄면 {@link Connection} 에 알리는 껍데기다.
 * 플러그인용이 아니다.
 */
public final class VirtualChannel extends EmbeddedChannel {

    private final BooleanSupplier online;
    private final Supplier<SocketAddress> remote;
    private final EventLoop inline;
    /** 이 채널의 이벤트 루프 노릇을 하는 진짜 네트워크 스레드. */
    public interface Loop {
        boolean inNetworkThread();

        void execute(Runnable task);
    }

    /** 처리기가 달려 있는 동안의 진짜 네트워크 스레드(없으면 null — 호출 스레드에서 바로 돈다). */
    private volatile Loop loop;
    /** 접속이 열릴 때부터 패킷 바이트가 지나는 채널이면 진짜 채널과 잇는 처리기, 아니면 null. */
    private final WireLink wire;
    /** 접속 초기화 중에 난 오류({@link ServerChannels}). */
    Throwable initFailure;
    /** 처리기 구성이 바뀌면 부른다({@link #watch} 전에는 null). */
    private volatile Runnable watcher;
    private volatile ChannelPipeline watched;

    /**
     * @param online 접속이 아직 붙어 있는가
     * @param remote 원격 주소(모르면 null)
     */
    public VirtualChannel(BooleanSupplier online, Supplier<SocketAddress> remote) {
        super(DefaultChannelId.newInstance());
        this.online = online;
        this.remote = remote;
        this.wire = null;
        this.inline = inline(super.eventLoop());
    }

    /** 새 접속의 채널(패킷 바이트가 지난다). 바닐라처럼 처리기를 단 뒤 {@link #register} 한다. */
    public VirtualChannel(WireLink wire, Supplier<SocketAddress> remote) {
        super(DefaultChannelId.newInstance(), false, false);
        this.online = wire.real()::isActive;
        this.remote = remote;
        this.wire = wire;
        this.loop = wire;
        this.inline = inline(null);
    }

    private EventLoop inline(EventLoop embedded) {
        return (EventLoop) Proxy.newProxyInstance(EventLoop.class.getClassLoader(), new Class<?>[] {EventLoop.class}, new Inline(embedded));
    }

    /** 패킷 바이트가 지나는 채널이면 진짜 채널과 잇는 처리기, 아니면 null. */
    public WireLink wire() { return wire; }

    @Override
    protected SocketAddress localAddress0() { return wire == null ? super.localAddress0() : wire.real().localAddress(); }

    @Override
    public boolean isWritable() { return wire == null ? super.isWritable() : wire.real().isWritable(); }

    /** 파이프라인의 처리기 구성이 바뀔 때마다 부를 것을 건다. */
    public void watch(Runnable onChange) {
        ChannelPipeline raw = super.pipeline();
        this.watcher = onChange;
        this.watched = (ChannelPipeline) Proxy.newProxyInstance(ChannelPipeline.class.getClassLoader(), new Class<?>[] {ChannelPipeline.class}, (proxy, m, args) -> {
            Object out;
            try {
                out = m.invoke(raw, args);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
            String n = m.getName();
            if (n.startsWith("add") || n.startsWith("remove") || n.startsWith("replace")) watcher.run();
            return out == raw ? proxy : out;
        });
    }

    @Override
    public ChannelPipeline pipeline() {
        ChannelPipeline p = watched;
        return p != null ? p : super.pipeline();
    }

    /** 이 채널의 이벤트 루프를 진짜 네트워크 스레드로 바꾼다(null 이면 호출 스레드에서 바로 실행으로 되돌린다). */
    public void loop(Loop network) { loop = network; }

    /** 걸려 있는 네트워크 스레드(없으면 null). */
    public Loop loop() { return loop; }

    /** 이 스레드에서 다음 {@code execute} 하나를 줄 세우지 않고 그 자리에서 돌린다. */
    private static final ThreadLocal<Boolean> DIRECT = new ThreadLocal<>();

    /**
     * 네트워크 스레드에서: 작업을 이벤트 루프(패킷 라이브러리의 프록시일 수 있다)에 올리되 가상 채널에 닿으면 그 자리에서 끝낸다.
     * 작업이 도는 동안 처리기가 올리는 다른 작업은 보통대로 줄 끝에 선다.
     */
    public static void executeDirect(EventLoop loop, Runnable task) {
        Boolean before = DIRECT.get();
        DIRECT.set(Boolean.TRUE);
        try {
            loop.execute(task);
        } finally {
            restoreDirect(before);
        }
    }

    private static void restoreDirect(Boolean before) {
        if (before == null) DIRECT.remove();
        else DIRECT.set(before);
    }

    private void run(Runnable task) {
        Loop l = loop;
        Boolean direct = DIRECT.get();
        if (l != null && direct == null) {
            l.execute(task);
            return;
        }
        if (direct == null) {
            task.run();
            return;
        }
        DIRECT.remove();
        try {
            task.run();
        } finally {
            DIRECT.set(direct);
        }
    }

    /** {@code submit}·{@code invokeAll} 을 {@link #run} 위에서 돌리는 실행기. */
    private final class Submitter extends AbstractEventExecutor {
        @Override
        public void execute(Runnable task) { run(task); }

        @Override
        public boolean inEventLoop(Thread thread) {
            Loop l = loop;
            return l == null || (thread == Thread.currentThread() && l.inNetworkThread());
        }

        @Override
        public boolean isShuttingDown() { return false; }

        @Override
        public Future<?> shutdownGracefully(long quietPeriod, long timeout, TimeUnit unit) { return terminationFuture(); }

        @Override
        public Future<?> terminationFuture() { return newPromise(); }

        @Override
        @Deprecated
        public void shutdown() {}

        @Override
        public boolean isShutdown() { return false; }

        @Override
        public boolean isTerminated() { return false; }

        @Override
        public boolean awaitTermination(long timeout, TimeUnit unit) { return false; }
    }

    @Override
    public EventLoop eventLoop() {
        EventLoop e = inline;
        return e != null ? e : super.eventLoop();   // 상위 생성자가 등록하는 동안에는 아직 없다
    }

    @Override
    public boolean isActive() {
        if (!super.isActive()) return false;
        BooleanSupplier o = online;   // 상위 생성자가 등록하는 동안에는 아직 없다
        return o == null || o.getAsBoolean();
    }

    @Override
    protected SocketAddress remoteAddress0() { return isActive() ? remote.get() : null; }

    /** 끝 처리기를 지나쳐 출력 버퍼까지 온 것(있을 수 없다)은 버린다. */
    @Override
    protected void handleOutboundMessage(Object msg) { ReferenceCountUtil.release(msg); }

    @Override
    protected void handleInboundMessage(Object msg) { ReferenceCountUtil.release(msg); }

    /** 이 접속의 파이프라인을 닫는다(접속이 끊겼을 때). 라이브러리는 닫힘 알림으로 자기 처리기를 걷는다. */
    public void disconnected() {
        if (super.isOpen()) close();
    }

    /** 호출 스레드에서 바로(처리기가 달려 있으면 네트워크 스레드에서) 실행하는 이벤트 루프. 예약은 공용 예약기, 그 밖의 메서드는 내장 루프에 맡긴다. */
    private final class Inline implements InvocationHandler {
        private final EventLoop delegate;
        private final Submitter submitter = new Submitter();

        Inline(EventLoop delegate) { this.delegate = delegate; }

        @Override
        public Object invoke(Object proxy, java.lang.reflect.Method m, Object[] args) throws Throwable {
            String n = m.getName();
            Object target = delegate != null ? delegate : VirtualChannel.super.eventLoop();
            switch (n) {
                case "execute":
                    if (args != null && args.length == 1) {
                        run((Runnable) args[0]);
                        return null;
                    }
                    break;
                case "inEventLoop":
                    return loop == null || submitter.inEventLoop(args == null || args.length == 0 ? Thread.currentThread() : (Thread) args[0]);
                case "next":
                    return proxy;
                case "equals":
                    if (args != null && args.length == 1) return proxy == args[0];
                    break;
                case "hashCode":
                    if (args == null || args.length == 0) return System.identityHashCode(proxy);
                    break;
                case "toString":
                    if (args == null || args.length == 0) return "VirtualChannel.InlineEventLoop";
                    break;
                case "submit", "invokeAll", "invokeAny":
                    target = wire != null ? wire.real().eventLoop() : loop == null ? ImmediateEventExecutor.INSTANCE : submitter;   // 그 자리에서 돌고 끝난 future 를 준다
                    break;
                case "schedule", "scheduleAtFixedRate", "scheduleWithFixedDelay":
                    target = wire != null ? wire.real().eventLoop() : GlobalEventExecutor.INSTANCE;      // 진짜 예약기
                    break;
                default:
                    break;
            }
            try {
                return m.invoke(target, args);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
        }
    }
}

package net.minecraft.network;

import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import org.domi.furnace.api.internal.WireInternals.Stage;
import org.domi.furnace.compat.CompatInternals;
import org.domi.furnace.compat.nms.NmsCaller;
import org.domi.furnace.compat.nms.PacketDelivery;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;
import org.domi.furnace.compat.nms.VirtualChannel;
import org.domi.furnace.compat.nms.WirePackets;

/**
 * 연결 shim(Mojang 이름, N3 2단계 → ProtocolLib 다리 2b): 바닐라 {@code Connection} 의 이름·모양과, 패킷 라이브러리가 끼어드는 두 자리.
 * <p>
 * {@link #channel} 은 이 접속의 <b>가상 채널</b>({@link VirtualChannel})이다 — 접속이 붙어 있는 동안 활성이고, 파이프라인에는 바닐라와 같은 이름의
 * {@code "decoder"}·{@code "encoder"}(단계를 알리는 자리)와 이 연결({@code "packet_handler"})이 있다. 패킷 라이브러리(ProtocolLib)는 이 필드를 자기 프록시 채널로
 * 갈아 끼우고, {@link #send} 가 {@code channel.eventLoop().execute(…)} 로 올리는 작업 안의 패킷을 보고 바꾸거나 취소한다(바닐라와 같은 자리).
 * 작업이 실행되면 패킷이 파이프라인에 쓰이고(플러그인이 {@code channel.writeAndFlush(패킷)} 으로 직접 써도 같다) 끝 처리기가 Furnace 패킷으로 바꿔 내보낸다.
 * Furnace 가 스스로 보내는 패킷(채팅·엔티티 등)은 {@link #compatIntercept} 로 같은 자리를 지난다(2b-2). 클라이언트가 보낸 패킷은 {@link #compatReceive} 로
 * 바닐라처럼 파이프라인 머리에서 읽혀 {@code "decoder"} 뒤의 라이브러리 처리기를 지나 {@link #read} 에 닿는다(2b-3).
 * <p>
 * 플러그인이 채널을 갈아 끼우지 않고 파이프라인에 처리기만 달면(Paper 의 흔한 방법) {@link #compatRescanHandlers} 가 알아채고 이 접속에만 걸개
 * ({@link org.domi.furnace.compat.nms.PipelineTap})를 건다 — 그때부터 그 접속의 모든 패킷이 네트워크 스레드에서 {@link #compatPass}·{@link #compatPassInbound} 로
 * 파이프라인을 지난다. 처리기가 모두 빠지면 걸개를 떼고 원래의 빠른 길로 돌아간다.
 * <p>
 * 접속이 열릴 때 끼어든 플러그인이 있으면({@link org.domi.furnace.compat.nms.ServerChannels}) 핸드셰이크부터 이 연결이 있다. 게임에 들어가기 전 단계의 패킷은
 * 서버가 값으로 주고받지 않으므로 본문 바이트를 여기서 패킷으로 풀어 같은 파이프라인을 지나게 한다({@link #compatWireWrite}·{@link #compatDecoded}).
 */
@org.domi.furnace.compat.nms.NmsInheritable
public class Connection extends SimpleChannelInboundHandler<Packet<?>> {

    /** 바닐라: 채널에 걸린 지금 단계. 인코더·디코더와 패킷 라이브러리가 읽는다. */
    public static final io.netty.util.AttributeKey<ConnectionProtocol> ATTRIBUTE_PROTOCOL = io.netty.util.AttributeKey.valueOf("protocol");

    /** Paper: {@link #setProtocol} 로 마지막에 정한 단계. */
    public ConnectionProtocol protocol;

    /** 바닐라: 이 연결의 Netty 채널(패킷 라이브러리가 갈아 끼울 수 있게 비정적·비 final). */
    public Channel channel;

    /** 바닐라(Paper 가 더한 칸들 포함): 이 접속의 먼 쪽 주소 — {@link #getRemoteAddress} 가 읽을 때마다 접속한 플레이어의 주소로 맞춘다. */
    public java.net.SocketAddress address;

    /** Paper: 프록시(BungeeCord·Velocity)가 알려 준 접속자 UUID. 프록시 없이 들어온 접속은 null. */
    public java.util.UUID spoofedUUID;

    /** Paper: 프록시가 알려 준 프로필 속성(스킨 등). 프록시 없이 들어온 접속은 null. */
    public com.mojang.authlib.properties.Property[] spoofedProfile;

    /** Paper: 접속 준비 중인가(바닐라 로그인 처리 중 표시). 이미 접속을 마친 연결이라 false. */
    public boolean preparing;

    /** Paper: 접속 처리 대기 중인가(접속 대기열). Furnace 는 접속을 이미 마친 플레이어에게만 연결을 만든다. */
    public boolean isPending;

    /** Paper: 패킷 한도 검사에서 면제인가. */
    public boolean queueImmunity;

    /** Paper: 접속자가 핸드셰이크에서 보낸 서버 주소. 이 shim 은 핸드셰이크를 거치지 않아 Paper 의 처음 값. */
    public java.lang.String hostname = "";

    /** Paper: 접속자 클라이언트의 프로토콜 번호(핸드셰이크 값). */
    public int protocolVersion;

    /** Paper: 핸드셰이크의 가상 호스트. */
    public java.net.InetSocketAddress virtualHost;

    // Paper 의 보내기 줄: 준비 안 된 패킷이 있으면 뒤의 것까지 세운다. Furnace 의 보내기는 서버가 차례를 지키므로 줄에 세우는 일이 없어 늘 비어 있고, 줄을 보는
    // Paper 몸통(execute·processQueue·clearPacketQueue …)은 "기다리는 것이 없다"로 돈다.
    private final java.util.Queue<PacketHolder> queue = new java.util.concurrent.ConcurrentLinkedQueue<>();
    private final java.util.Queue<Runnable> pendingTasks = new java.util.concurrent.ConcurrentLinkedQueue<>();
    /** Paper: {@code disableAutomaticFlush} 부터 {@code enableAutomaticFlush} 까지 거짓. 실제 내보내기는 서버가 정한다(받기만 한다). */
    volatile boolean canFlush = true;
    private final java.util.concurrent.atomic.AtomicInteger packetWrites = new java.util.concurrent.atomic.AtomicInteger();
    private int flushPacketsStart;
    private final Object flushLock = new Object();
    /** Paper: 패킷 한도를 넘겨 끊는 중인가. 한도 검사는 서버가 한다. */
    private boolean stopReadingPackets;

    /** Paper: 줄에 선 패킷 하나. */
    static class PacketHolder {
        final Packet<?> packet;
        final PacketSendListener listener;
        private final java.util.concurrent.atomic.AtomicBoolean isConsumed = new java.util.concurrent.atomic.AtomicBoolean(false);

        public PacketHolder(Packet<?> packet, PacketSendListener listener) {
            this.packet = packet;
            this.listener = listener;
        }

        public boolean tryMarkConsumed() { return isConsumed.compareAndSet(false, true); }

        public boolean isConsumed() { return isConsumed.get(); }
    }

    /** 이 연결을 쓰는 서버 쪽 처리자. 접속이 열릴 때 만든 연결은 게임에 들어가기 전까지 null. */
    private volatile PacketListener packetListener;
    private final VirtualChannel virtual;
    /** 호환 모듈 전용. */
    protected Connection() { this((PacketListener) null); }

    /**
     * 바닐라 생성자(플러그인이 만든 플레이어용 연결 — {@code placeNewPlayer} 에 넘긴다). 아무 데도 이어지지 않은 연결이며 {@link #channel} 은 플러그인이 바꿔 끼울 수 있다.
     */
    public Connection(PacketFlow side) {
        this((PacketListener) null);
    }

    /** 호환 모듈 전용: 이 연결을 쓰는 서버 쪽 처리자. */
    public Connection(PacketListener packetListener) {
        this.packetListener = packetListener;
        this.wire = null;
        if (packetListener instanceof net.minecraft.server.network.ServerGamePacketListenerImpl l) {
            this.virtual = new VirtualChannel(l::isAcceptingMessages, () -> l.furnacePlayer().address());
        } else {
            // 서버 쪽 처리자가 없는 연결(시험·자리표시) — 붙어 있지 않은 채널
            this.virtual = new VirtualChannel(() -> false, () -> null);
        }
        this.channel = virtual;
        this.sink = new Sink();
        this.decoder = new PacketDecoder(PacketFlow.SERVERBOUND);
        this.encoder = new PacketEncoder(PacketFlow.CLIENTBOUND);
        setProtocol(ConnectionProtocol.PLAY);
        virtual.pipeline().addLast(SINK, sink);   // 쓰기의 끝 — 아래 Sink
        virtual.pipeline().addLast("decoder", decoder);
        virtual.pipeline().addLast("encoder", encoder);
        virtual.pipeline().addLast("packet_handler", this);
        if (packetListener instanceof net.minecraft.server.network.ServerGamePacketListenerImpl) virtual.watch(this::compatRescanHandlers);
    }

    /** 바닐라: 이 연결의 단계를 바꾼다. 진짜 접속의 단계는 서버가 정하고, 이것은 그 단계를 채널에 알리는 표시다. */
    public void setProtocol(ConnectionProtocol state) {
        this.protocol = state;
        channel.attr(ATTRIBUTE_PROTOCOL).set(state);
        channel.attr(net.minecraft.network.protocol.BundlerInfo.BUNDLER_PROVIDER).set(state);
    }

    // ------------------------------------------------------------------ 접속이 열릴 때부터 패킷 바이트가 지나는 연결

    /** 진짜 채널과 잇는 처리기. 접속이 열릴 때 끼어든 플러그인이 없었으면 null(이 채널에 바이트는 흐르지 않는다). */
    private final org.domi.furnace.compat.nms.WireLink wire;
    /** 바이트를 흘려 넣는 자리({@code "splitter"} 다음부터 읽히고 {@code "encoder"} 앞부터 쓰인다). */
    private ChannelHandlerContext readFrom, writeFrom;

    /** 호환 모듈 전용: 새 접속의 연결. 파이프라인은 {@link #compatConfigure} 가 채운다. */
    public static Connection compatOpen(org.domi.furnace.compat.nms.WireLink wire) { return new Connection(wire); }

    private Connection(org.domi.furnace.compat.nms.WireLink wire) {
        this.packetListener = null;
        this.wire = wire;
        this.virtual = new VirtualChannel(wire, () -> {
            PacketListener l = packetListener;
            java.net.SocketAddress a = l instanceof net.minecraft.server.network.ServerGamePacketListenerImpl s ? s.furnacePlayer().address() : null;
            return a != null ? a : wire.real().remoteAddress();
        });
        this.channel = virtual;
        this.sink = new Sink();
        this.decoder = new PacketDecoder(PacketFlow.SERVERBOUND);
        this.encoder = new PacketEncoder(PacketFlow.CLIENTBOUND);
        setProtocol(ConnectionProtocol.HANDSHAKING);
        decoder.wired = this;
        encoder.bytesFlow = true;
        virtual.watch(this::compatRescanHandlers);
    }

    /** 바닐라에 있지만 진짜 일은 서버의 채널이 하는 자리 — 플러그인이 이름으로 앞뒤를 고를 수 있게 둔다. */
    private static final class Mark extends io.netty.channel.ChannelHandlerAdapter {}

    /** 바이트가 가상 파이프라인을 나가는 자리({@code "prepender"}): 이 아래(프레임·암호화 바이트 자리)로는 흘리지 않는다. */
    private final class Exit extends io.netty.channel.ChannelOutboundHandlerAdapter {
        @Override
        public void write(ChannelHandlerContext ctx, Object msg, io.netty.channel.ChannelPromise promise) {
            if (msg instanceof io.netty.buffer.ByteBuf body) wire.toSocket(body, promise);
            else sink.write(ctx, msg, promise);
        }

        @Override
        public void flush(ChannelHandlerContext ctx) {
            if (CAPTURE.get() == null) wire.flushSocket();   // 받아 두는 중(compatPass)이면 아직 나간 것이 없다
        }
    }

    /** 호환 모듈 전용: 바닐라와 같은 이름·순서로 처리기를 단다(바닐라 {@code configureSerialization}·{@code configurePacketHandler}). */
    public void compatConfigure() {
        io.netty.channel.ChannelPipeline p = virtual.pipeline();
        p.addFirst(SINK, sink);
        p.addLast("timeout", new Mark()).addLast("legacy_query", new Mark()).addLast("splitter", new Mark());
        p.addLast("decoder", decoder).addLast("prepender", new Exit()).addLast("encoder", encoder).addLast("packet_handler", this);
        readFrom = p.context("splitter");
        writeFrom = p.context(encoder);
    }

    /** 호환 모듈 전용: 이 연결의 가상 채널. */
    public VirtualChannel compatVirtual() { return virtual; }

    /** 호환 모듈 전용(네트워크 스레드): 클라이언트가 보낸 패킷 본문. */
    public void compatWireRead(Object body) { readFrom.fireChannelRead(body); }

    /** 호환 모듈 전용(네트워크 스레드): 한 번에 읽은 것이 끝났다. */
    public void compatWireReadComplete() { readFrom.fireChannelReadComplete(); }

    /** {@code "decoder"}·{@code "encoder"} 가 알리고 있는 단계. 바꾸는 것은 네트워크 스레드뿐이다. */
    private volatile Stage stage = Stage.HANDSHAKE;
    /** 바이트를 보는 플러그인 처리기가 있는가. */
    private volatile boolean bytesSeen = true;
    /** 보내는·받는 패킷 객체를 보는 플러그인 처리기가 있는가({@link #seesOutbound} 는 게임 중 걸개가 걸렸는가다). */
    private volatile boolean objectsOut, objectsIn;

    /** 서버의 지금 단계. 바뀌었으면 {@code "decoder"}·{@code "encoder"} 도 맞춘다. 네트워크 스레드 전용. */
    private Stage stage() {
        Stage now = wire.server().stage();
        if (now != stage) {
            setProtocol(WirePackets.protocol(now, PacketFlow.SERVERBOUND));
            stage = now;
            // Paper: 로그인 단계의 처리자를 처리기가 볼 수 있게 — Floodgate 는 이것으로 자기 프로필을 넣고 로그인을 잇는다
            if (now == Stage.LOGIN && packetListener == null && org.domi.furnace.api.Furnace.serverOrNull() != null) {
                compatLogin(new net.minecraft.server.network.ServerLoginPacketListenerImpl(net.minecraft.server.MinecraftServer.getServer(), this),
                        wire.real().remoteAddress());
            }
        }
        return now;
    }

    /** 호환 모듈 전용(네트워크 스레드): 본문을 이 파이프라인에 흘릴 까닭이 없는가 — 게임 중이고 바이트를 보는 처리기가 없다(패킷 객체는 걸개·다리가 보여 준다). */
    public boolean compatBytesUnseen() { return stage() == Stage.PLAY && !bytesSeen; }

    /**
     * 호환 모듈 전용(네트워크 스레드): 서버가 보내는 패킷 본문. 게임에 들어가기 전이고 이 종류를 볼 처리기가 있으면 패킷으로 풀어 파이프라인 끝에서부터
     * 바닐라처럼 지나게 하고, 남은 것을 다시 본문으로 바꿔 바이트 자리를 지나 내보낸다. 손대지 않은 패킷은 원래 본문 그대로 나간다.
     */
    public void compatWireWrite(io.netty.buffer.ByteBuf body, io.netty.channel.ChannelPromise done) {
        Stage now = stage();
        if (now == Stage.PLAY || !shows(now, PacketFlow.CLIENTBOUND, body)) {
            writeBody(body, done);
            return;
        }
        Packet<?> packet;
        io.netty.buffer.ByteBuf before;
        java.util.List<Packet<?>> left;
        try {
            packet = WirePackets.read(now, PacketFlow.CLIENTBOUND, body);
        } catch (java.io.IOException | RuntimeException | LinkageError e) {
            NmsCaller.warnOnceAs(now + " 0x" + Integer.toHexString(body.getByte(body.readerIndex())), "wire-out", "compat.pl-out-show-failed", String.valueOf(e));
            writeBody(body, done);
            return;
        }
        String name = packet.getClass().getSimpleName();
        before = untouched(now, PacketFlow.CLIENTBOUND, body, "compat.pl-out-convert-back-failed");
        // 게임 중 서버 패킷과 같다: 주 스레드에서 돌아야 하는 리스너도 이 자리에서 돌게 표시한다(나중으로 미루면 뒤 패킷보다 늦게 나간다).
        // 상태 조회와 암호화 요청은 바닐라도 네트워크 스레드에서 보내므로 표시하지 않는다
        boolean main = now != Stage.STATUS && !(packet instanceof net.minecraft.network.protocol.login.ClientboundHelloPacket);
        try (var primary = main && compatProxied() ? org.domi.furnace.compat.thread.PrimaryThread.enter() : null) {
            left = compatPass(packet);
        } catch (RuntimeException e) {   // 처리기가 던졌다 — 게임 중과 같이 원래 패킷을 보낸다
            NmsCaller.warnOnceAs(name, "wire-out-handler", "compat.pl-out-intercept-error", String.valueOf(e.getCause() == null ? e : e.getCause()));
            left = java.util.List.of(packet);
        }
        boolean sent = false;
        for (int i = 0; i < left.size(); i++) {
            Packet<?> p = left.get(i);
            io.netty.buffer.ByteBuf out = before == null && p == packet ? null : rewrite(now, PacketFlow.CLIENTBOUND, p, "compat.pl-out-convert-back-failed");
            if (out == null ? p == packet || left.size() == 1 : out.equals(before) && p == packet) {
                io.netty.util.ReferenceCountUtil.release(out);
                out = body.retainedSlice();
            }
            if (out == null) continue;
            sent = true;
            writeBody(out, i == left.size() - 1 ? done : done.channel().newPromise());
        }
        io.netty.util.ReferenceCountUtil.release(before);
        body.release();
        if (!sent) wire.server().dropped();
        if (!sent) done.trySuccess();
    }

    /** 이 단계의 본문을 패킷으로 풀어 보일 것인가: 패킷 라이브러리가 끼어 있고 그 종류를 듣거나, 패킷 객체를 보는 처리기가 달려 있다. */
    private boolean shows(Stage now, PacketFlow flow, io.netty.buffer.ByteBuf body) {
        boolean all = flow == PacketFlow.CLIENTBOUND ? objectsOut : objectsIn;
        return (all || compatProxied()) && WirePackets.shows(now, flow, body, all);
    }

    /** 패킷 → 본문. 못 바꾸면 한 번 경고하고 null. */
    private static io.netty.buffer.ByteBuf rewrite(Stage now, PacketFlow flow, Packet<?> packet, String warning) {
        try {
            return WirePackets.write(now, flow, packet);
        } catch (RuntimeException | LinkageError e) {
            NmsCaller.warnOnceAs(packet.getClass().getSimpleName(), "wire-back-" + flow, warning, String.valueOf(e));
            return null;
        }
    }

    /**
     * 처리기가 손대지 않았으면 다시 썼을 때 나올 본문(비교 기준). 보여 줄 패킷이 아니라 따로 읽은 것을 쓴다 — 플러그인 메시지처럼 안에 버퍼를 담은 패킷은
     * 한 번 쓰면 비워진다. 다시 쓸 수 없는 값이면 null(처리기는 보고 버릴 수만 있다).
     */
    private static io.netty.buffer.ByteBuf untouched(Stage now, PacketFlow flow, io.netty.buffer.ByteBuf body, String warning) {
        try {
            return rewrite(now, flow, WirePackets.read(now, flow, body), warning);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);   // 방금 같은 본문을 끝까지 읽었다
        }
    }

    /** 처리기에 보이는 중인 받은 패킷 하나. 처리기를 지나 {@link #read} 에 닿으면 used. */
    private static final class Reading {
        final Packet<?> packet;
        final io.netty.buffer.ByteBuf body, before;
        boolean used;
        Throwable failure;

        Reading(Packet<?> packet, io.netty.buffer.ByteBuf body, io.netty.buffer.ByteBuf before) {
            this.packet = packet;
            this.body = body;
            this.before = before;
        }
    }

    /** 네트워크 스레드 전용. */
    private Reading reading;

    /**
     * {@code "decoder"} 가 받은 본문(네트워크 스레드). 게임에 들어가기 전이고 이 종류를 볼 처리기가 뒤에 있으면 바닐라처럼 패킷으로 풀어 지나게 한다 —
     * 끝({@link #read})에 닿은 것만 서버에 간다. 잘못된 패킷이면 바닐라처럼 던져 끊는다(처리기를 건너뛰어 서버에 닿을 길이 없게).
     */
    void compatDecoded(ChannelHandlerContext ctx, io.netty.buffer.ByteBuf body) throws Exception {
        Stage now = stage();
        if (now == Stage.PLAY || !shows(now, PacketFlow.SERVERBOUND, body)) {
            wire.toServer(body);
            return;
        }
        Packet<?> packet;
        try {
            packet = WirePackets.read(now, PacketFlow.SERVERBOUND, body);
        } catch (LinkageError e) {
            NmsCaller.warnOnceAs(now + " 0x" + Integer.toHexString(body.getByte(body.readerIndex())), "wire-in", "compat.pl-in-show-failed", String.valueOf(e));
            wire.toServer(body);
            return;
        } catch (Exception e) {
            body.release();
            throw e instanceof io.netty.handler.codec.DecoderException ? e : new io.netty.handler.codec.DecoderException(e);
        }
        Reading outer = reading;
        Reading r = new Reading(packet, body, untouched(now, PacketFlow.SERVERBOUND, body, "compat.pl-in-convert-back-failed"));
        reading = r;
        try {
            ctx.fireChannelRead(packet);
        } finally {
            reading = outer;
            io.netty.util.ReferenceCountUtil.release(r.before);
            if (r.failure != null && !r.used) {   // 처리기가 던졌다 — 게임 중과 같이 원래 패킷을 처리한다
                NmsCaller.warnOnceAs(packet.getClass().getSimpleName(), "wire-in-handler", "compat.pl-in-intercept-error", String.valueOf(r.failure));
                wire.toServer(body);
            } else {
                body.release();
            }
        }
    }

    /** 처리기를 지난 받은 패킷이나 플러그인이 넣은 패킷을 게임에 들어가기 전의 서버에 넘긴다. 이 단계의 패킷이 아니면(미뤘다 늦게 온 것 등) 경고하고 버린다. */
    private void toServer(Packet<?> packet) {
        if (!wire.inNetworkThread()) {
            wire.execute(() -> toServer(packet));
            return;
        }
        Stage now = stage();
        Reading r = reading;
        if (r != null && r.packet == packet && !r.used) {
            r.used = true;
            io.netty.buffer.ByteBuf out = r.before == null ? null : rewrite(now, PacketFlow.SERVERBOUND, packet, "compat.pl-in-convert-back-failed");
            if (out == null || out.equals(r.before)) {
                io.netty.util.ReferenceCountUtil.release(out);
                out = r.body.retainedSlice();
            }
            wire.toServer(out);
            return;
        }
        io.netty.buffer.ByteBuf out = rewrite(now, PacketFlow.SERVERBOUND, packet, "compat.pl-in-inject-failed");
        if (out != null) wire.toServer(out);
    }

    /** 플러그인이 게임에 들어가기 전의 접속에 보낸 패킷을 본문으로 바꿔 바이트 자리로 흘린다(네트워크 스레드). */
    private void writeBeforePlay(Packet<?> packet, io.netty.channel.ChannelPromise promise) {
        io.netty.buffer.ByteBuf body;
        try {
            body = WirePackets.write(stage(), PacketFlow.CLIENTBOUND, packet);
        } catch (RuntimeException | LinkageError e) {
            promise.tryFailure(e);
            if (SENDING.get() == null) warnWrite(packet, e);
            return;
        }
        writeFrom.write(body, promise);
    }

    /** 본문을 바이트 자리의 첫 처리기부터 흘린다. 처리기가 던진 오류는 바닐라처럼 파이프라인 머리에서부터 알린다. */
    private void writeBody(io.netty.buffer.ByteBuf body, io.netty.channel.ChannelPromise done) {
        io.netty.channel.ChannelPromise p = writeFrom.newPromise();
        p.addListener(f -> {
            if (f.isSuccess()) {
                done.trySuccess();
                return;
            }
            done.tryFailure(f.cause());
            if (virtual.isOpen() && !(f.cause() instanceof java.nio.channels.ClosedChannelException)) virtual.pipeline().fireExceptionCaught(f.cause());
        });
        writeFrom.write(body, p);
    }

    /** 호환 모듈 전용(네트워크 스레드): 서버가 쌓아 둔 것을 내보낸다. */
    public void compatWireFlush() { writeFrom.flush(); }

    /** 호환 모듈 전용(네트워크 스레드): 접속의 압축이 켜졌다 — Paper 처럼 처리기 이름을 더하고 이벤트를 알린다(가상 채널의 본문은 늘 압축이 풀려 있다). */
    public void compatWireCompression() {
        io.netty.channel.ChannelPipeline p = virtual.pipeline();
        if (p.get("compress") != null) return;
        p.addAfter("splitter", "decompress", new Mark()).addAfter("prepender", "compress", new Mark());
        p.fireUserEventTriggered(io.papermc.paper.network.ConnectionEvent.COMPRESSION_THRESHOLD_SET);
    }

    /** 호환 모듈 전용: 게임에 들어간 플레이어의 연결 — 접속이 열릴 때 만든 것이 있으면 그것(같은 채널), 없으면 새로. */
    public static Connection compatFor(net.minecraft.server.network.ServerGamePacketListenerImpl listener) {
        Connection c = org.domi.furnace.compat.nms.ServerChannels.connectionOf(listener::furnacePlayer);
        if (c == null) return new Connection(listener);
        c.packetListener = listener;
        c.compatRescanHandlers();
        return c;
    }

    /** 호환 모듈 전용: 플러그인이 이 프로필로 로그인을 잇는다({@code ServerLoginPacketListenerImpl#startClientVerification}). 아무 스레드. */
    public void compatVerify(com.mojang.authlib.GameProfile profile) {
        if (wire == null) return;
        if (!wire.inNetworkThread()) {
            wire.execute(() -> compatVerify(profile));
            return;
        }
        java.util.List<String[]> properties = new java.util.ArrayList<>();
        for (var p : profile.getProperties().values()) properties.add(new String[] {p.getName(), p.getValue(), p.getSignature()});
        wire.server().verify(profile.getId(), profile.getName(), properties, address);
    }

    /** 호환 모듈 전용: 로그인 단계의 처리자를 단다. 게임 중 되돌아온 접속이면 있던 것을 둔다. */
    public void compatLogin(PacketListener listener, java.net.SocketAddress from) {
        if (packetListener != null) return;
        if (address == null) address = from;
        packetListener = listener;
    }

    // ------------------------------------------------------------------ 플러그인이 파이프라인에 단 처리기

    static final String SINK = "furnace_sink";

    private final Sink sink;
    private final PacketDecoder decoder;
    private final PacketEncoder encoder;

    /** 패킷 객체를 보는 플러그인 처리기가 보내는·받는 쪽에 있어 걸개가 걸려 있는가. 둘 다 거짓이면 이 접속은 걸개가 없다. */
    private volatile boolean seesOutbound;
    private volatile boolean seesInbound;
    /** 바이트 자리(소켓과 {@code "decoder"} 사이)의 마지막 플러그인 처리기 — 패킷 객체는 그 뒤부터 읽힌다. 없으면 null. */
    private volatile ChannelHandlerContext lastByteReader;
    private boolean closed;

    /** 다른 다리(ProtocolLib)가 맡은 처리기의 클래스 로더 — 걸개를 켜는 까닭으로 세지 않는다. */
    private static volatile ClassLoader covered;

    /** 호환 모듈 전용: 이 로더의 처리기는 다른 다리가 맡는다(null 이면 없음). 이미 있는 접속은 부른 쪽이 {@link #compatRescanHandlers} 로 다시 훑는다. */
    public static void compatCoverHandlersOf(ClassLoader library) { covered = library; }

    /** 호환 모듈 전용: {@link #compatCoverHandlersOf} 로 정한 로더(없으면 null). */
    public static ClassLoader compatCovered() { return covered; }

    /** 패킷 라이브러리가 번들을 듣는가 — 번들은 통째로 보여야 하므로 걸개를 켠다. */
    private static volatile boolean coveredBundles;

    /** 호환 모듈 전용: 맡은 라이브러리({@link #compatCoverHandlersOf})가 번들을 듣는가. 바꾸면 부른 쪽이 {@link #compatRescanHandlers} 로 다시 훑는다. */
    public static void compatCoverBundles(boolean listened) { coveredBundles = listened; }

    /** 호환 모듈 전용: 보내는 패킷이 모두 {@link #compatPass} 를 지나는 접속인가. */
    public boolean compatHandlersSeeOutbound() { return seesOutbound; }

    /** 호환 모듈 전용: 보내는 패킷 객체를 보는 플러그인 처리기가 있는가(없이 걸개만 걸렸으면 라이브러리가 번들을 듣는 것이다). */
    public boolean compatObjectsOut() { return objectsOut; }

    /** 호환 모듈 전용: 받는 패킷이 모두 {@link #compatPassInbound} 를 지나는 접속인가. */
    public boolean compatHandlersSeeInbound() { return seesInbound; }

    /** 호환 모듈 전용: 패킷 라이브러리가 {@link #channel} 을 자기 프록시로 바꿔 두었는가. */
    public boolean compatProxied() { return channel != virtual; }

    /**
     * 호환 모듈 전용: 파이프라인을 훑어 플러그인 처리기가 있으면 걸개를 걸고 없으면 뗀다. 처리기를 더하거나 뺄 때마다 불린다(아무 스레드).
     * 바이트가 흐르지 않는 자리의 바이트 처리기(접속이 열릴 때 끼어들지 않은 연결의 전부, 끼어든 연결에서는 {@code "splitter"} 아래)는 패킷 객체를 받으면 깨지므로
     * 건너뛰고 한 번 경고한다.
     */
    public void compatRescanHandlers() {
        Scan now = scan();
        if (wire != null) bytesSeen = now.bytes;
        objectsOut = now.out;
        objectsIn = now.in;
        if (!(packetListener instanceof net.minecraft.server.network.ServerGamePacketListenerImpl l)) {
            // 게임에 들어가는 접속인데 아직 아무도 ServerPlayer#connection 을 읽지 않았다. 패킷 객체를 보는 처리기가 있으면 지금 만든다 —
            // 만들면서 compatFor 가 이 연결에 붙이고 다시 훑는다.
            org.domi.furnace.api.entity.Player p = entering;
            if (p == null) return;
            if (now.out || now.in || coveredBundles) ((org.bukkit.craftbukkit.entity.CraftPlayer) org.domi.furnace.compat.paper.Compat.player(p)).getHandle();
            return;
        }
        synchronized (this) {
            if (closed) return;
            Scan s = scan();
            if (s.byteWriter || s.byteReader != null) NmsCaller.warnOnce("byte-handler", "compat.netty-byte-handler");
            encoder.skipByteHandlers = s.byteWriter;
            lastByteReader = wire == null ? s.byteReader : s.bytes ? virtual.pipeline().context(decoder) : null;
            objectsOut = s.out;
            boolean out = s.out || coveredBundles;
            if (out == seesOutbound && s.in == seesInbound) {
                if (!out && !s.in) virtual.loop(idleLoop(s));
                return;
            }
            org.domi.furnace.api.internal.ConnectionInternals net = CompatInternals.get().connection(l.furnacePlayer());
            if (net == null) return;   // 접속이 없는 가짜 플레이어 — 지나갈 패킷이 없다
            boolean on = out || s.in;
            virtual.loop(on ? new TapLoop(net) : idleLoop(s));
            seesOutbound = out;
            seesInbound = s.in;
            net.tap(on ? new org.domi.furnace.compat.nms.PipelineTap(this, l.furnacePlayer()) : null);
        }
    }

    /**
     * 걸개가 없는 게임 중의 이벤트 루프. 바이트가 이 파이프라인을 지나면 진짜 네트워크 스레드, 아니면 부른 스레드에서 바로(null) — 플러그인이 보낸 패킷이
     * 서버가 같은 스레드에서 보낸 패킷과 순서를 지킨다.
     */
    private VirtualChannel.Loop idleLoop(Scan s) { return s.bytes ? wire : null; }

    /** 게임에 들어가는 플레이어(접속이 열릴 때 만든 연결만). */
    private volatile org.domi.furnace.api.entity.Player entering;

    /** 호환 모듈 전용: 이 접속의 플레이어가 생겼다(첫 play 패킷 전) — 접속이 열릴 때 단 처리기도 그 패킷부터 본다. */
    public void compatEntering(org.domi.furnace.api.entity.Player player) {
        entering = player;
        compatRescanHandlers();
    }

    /**
     * 파이프라인에 있는 플러그인 처리기.
     *
     * @param out        보내는 패킷 객체를 보는 것이 있는가
     * @param in         받는 패킷 객체를 보는 것이 있는가
     * @param byteWriter 바이트가 흐르지 않는 자리에 보내는 바이트 처리기가 있는가
     * @param byteReader 바이트가 흐르지 않는 자리의 마지막 받는 바이트 처리기(없으면 null)
     * @param bytes      바이트가 흐르는 연결의 바이트 자리에 처리기가 있는가
     */
    private record Scan(boolean out, boolean in, boolean byteWriter, ChannelHandlerContext byteReader, boolean bytes) {}

    private Scan scan() {
        io.netty.channel.ChannelPipeline pipe = virtual.pipeline();
        java.util.List<String> names = pipe.names();   // 소켓 쪽 → 끝 쪽
        int decoderAt = names.indexOf("decoder"), encoderAt = names.indexOf("encoder"), endAt = names.indexOf("packet_handler");
        int splitterAt = names.indexOf("splitter"), prependerAt = names.indexOf("prepender");   // 바이트가 흐르는 연결에만 있다
        boolean out = false, in = false, byteWriter = false, bytes = false;
        if (encoderAt < 0) return new Scan(false, false, false, null, true);   // 아직 처리기를 달기 전
        ChannelHandlerContext byteReader = null;
        for (int i = 0; i < names.size(); i++) {
            ChannelHandlerContext ctx = pipe.context(names.get(i));
            if (ctx == null) continue;   // 꼬리 자리거나 그 사이 빠졌다
            io.netty.channel.ChannelHandler h = ctx.handler();
            if (h == this || h == sink || h == decoder || h == encoder || h instanceof Mark || h instanceof Exit) continue;
            ClassLoader c = covered;
            if (c != null && h.getClass().getClassLoader() == c) continue;
            if (wire != null && i < encoderAt) bytes = true;
            if (overrides(h, "write", ChannelHandlerContext.class, Object.class, io.netty.channel.ChannelPromise.class)) {
                if (i > encoderAt) out = true;
                else if (i < prependerAt || wire == null) byteWriter = true;
            }
            if (overrides(h, "channelRead", ChannelHandlerContext.class, Object.class)) {
                if (i <= decoderAt) byteReader = wire == null || i < splitterAt ? ctx : byteReader;
                else if (i < endAt) in = true;
            }
        }
        return new Scan(out, in, byteWriter, byteReader, bytes);
    }

    /** 걸개가 걸린 동안의 이벤트 루프: 작업 안에서 이 접속으로 보낸 패킷이 그 자리에서 나간다. */
    private record TapLoop(org.domi.furnace.api.internal.ConnectionInternals net) implements VirtualChannel.Loop {
        @Override
        public boolean inNetworkThread() { return net.inNetworkThread(); }

        @Override
        public void execute(Runnable task) { net.execute(task); }
    }

    /** 처리기가 이 메서드를 스스로 정의했는가(netty 의 그대로 넘기는 어댑터 것이 아닌가). */
    private static boolean overrides(io.netty.channel.ChannelHandler h, String method, Class<?>... params) {
        try {
            Class<?> d = h.getClass().getMethod(method, params).getDeclaringClass();
            return d != io.netty.channel.ChannelDuplexHandler.class && d != io.netty.channel.ChannelOutboundHandlerAdapter.class
                    && d != io.netty.channel.ChannelInboundHandlerAdapter.class;
        } catch (NoSuchMethodException e) {
            return false;   // 그 방향의 처리기가 아니다
        }
    }

    /**
     * 호환 모듈 전용(걸개, 네트워크 스레드): 서버가 보내는 패킷 하나를 파이프라인 끝에서 써서 처리기(와 있으면 패킷 라이브러리)를 지나게 하고,
     * 소켓 자리에 닿은 패킷을 닿은 순서대로 돌려준다 — 비었으면 버린 것, 여럿이면 처리기가 더 쓴 것이다.
     * 처리기가 던져서 아무것도 닿지 않았으면 그 오류를 던진다.
     */
    public java.util.List<Packet<?>> compatPass(Packet<?> packet) {
        Capture c = new Capture(this, packet, new java.util.ArrayList<>(1));
        if (channel == virtual) c.run();
        else VirtualChannel.executeDirect(channel.eventLoop(), c);
        c.closed = true;
        if (c.unreadable) return java.util.List.of(packet);
        if (c.seen.isEmpty() && c.failure != null) throw new IllegalStateException("a pipeline handler failed: " + c.failure, c.failure);
        return c.seen;
    }

    /** {@link #compatPass} 의 받는 쪽: 처리기를 지나 {@link #read} 에 닿은 패킷을 순서대로 돌려준다. */
    public java.util.List<Packet<?>> compatPassInbound(Packet<?> packet) {
        Receive r = new Receive(this, new java.util.ArrayList<>(1));
        receiveInto(r, packet);
        if (r.seen.isEmpty() && r.failure != null) throw new IllegalStateException("a pipeline handler failed: " + r.failure, r.failure);
        return r.seen;
    }

    private void receiveInto(Receive r, Packet<?> packet) {
        Receive outer = RECEIVE.get();   // 리스너 안에서 넣은 패킷이 그 자리에서 다시 받기를 부를 때 바깥 것을 지킨다
        RECEIVE.set(r);
        try {
            ChannelHandlerContext after = lastByteReader;
            if (after != null && !after.isRemoved()) after.fireChannelRead(packet);
            else virtual.pipeline().fireChannelRead(packet);
        } finally {
            if (outer == null) RECEIVE.remove();
            else RECEIVE.set(outer);
        }
    }

    /** 받는 처리기가 던진 오류가 여기까지 온다. 걸개가 읽히는 중이면 걸개에 알려 원래 패킷을 처리하게 한다. */
    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        Receive r = RECEIVE.get();
        if (r != null && r.connection == this && r.seen != null) r.failure = cause;
        else if (reading != null && wire.inNetworkThread()) reading.failure = cause;
        else if (wire != null) wire.failed(cause);   // 바닐라처럼 까닭을 알리고 끊는다
        else ctx.fireExceptionCaught(cause);
    }

    /** 끝 처리기에 닿은 패킷을 내보낸다. 처리기를 모두 지났으므로 걸개에 다시 보이지 않는다. */
    private void deliver(net.minecraft.server.network.ServerGamePacketListenerImpl l, Packet<?> packet) {
        if (seesOutbound) PacketDelivery.deliverPastHandlers(l.furnacePlayer(), packet);
        else PacketDelivery.deliver(l.furnacePlayer(), packet);
    }

    /** 보내기 작업을 이벤트 루프에 올린다. 네트워크 스레드에서 부르면(처리기 안 등) 바닐라처럼 그 자리에서 쓴다. */
    private void submit(Packet<?> packet, PacketSendListener listener) {
        VirtualChannel.Loop net = virtual.loop();
        if (net == null) channel.eventLoop().execute(new Send(this, packet, listener));
        else if (net.inNetworkThread()) VirtualChannel.executeDirect(channel.eventLoop(), new Send(this, packet, listener));
        else channel.eventLoop().execute(new Send(this, packet, listener));
    }

    /** 바닐라: 이 연결이 받는 방향. */
    public PacketFlow getReceiving() { return PacketFlow.SERVERBOUND; }

    /** 바닐라: 이 연결이 보내는 방향(받는 방향의 반대). */
    public PacketFlow getSending() { return PacketFlow.CLIENTBOUND; }

    /** 바닐라(Paper): 접속한 플레이어. 게임 처리자면 그 플레이어, 아니면 공통 처리자의 Bukkit 플레이어의 핸들(없으면 null). */
    public net.minecraft.server.level.ServerPlayer getPlayer() {
        if (packetListener instanceof net.minecraft.server.network.ServerGamePacketListenerImpl g) return g.getPlayer();
        return null;
    }

    /** 바닐라(Paper): 먼 쪽 주소. 접속한 플레이어의 주소로 맞춘 값. */
    public java.net.SocketAddress getRemoteAddress() {
        refreshAddress();
        return address;
    }

    private void refreshAddress() {
        if (packetListener instanceof net.minecraft.server.network.ServerGamePacketListenerImpl l) {
            java.net.SocketAddress a = l.furnacePlayer().address();
            if (a != null) address = a;
        }
    }

    /** 바닐라: 같은 프로세스 안(메모리) 연결인가 — 이 연결은 늘 아니다. */
    public boolean isMemoryConnection() { return false; }

    /** 바닐라: 암호화됐는가. 진짜 접속은 서버가 켠 암호, 플러그인이 만든 연결은 {@link #setupEncryption} 을 불렀는가. */
    public boolean isEncrypted() {
        var server = furnaceWire();
        return server != null ? server.encrypted() : encrypted;
    }

    private boolean encrypted;

    /** 이 연결의 서버 쪽(진짜 접속). 플러그인이 만들어 아무 데도 안 이어진 연결이면 null. */
    private org.domi.furnace.api.internal.WireInternals furnaceWire() {
        if (wire != null) return wire.server();
        return packetListener instanceof net.minecraft.server.network.ServerGamePacketListenerImpl l && !l.compatOwn()
                ? CompatInternals.get().wire(CompatInternals.get().connection(l.furnacePlayer()).channel()) : null;
    }

    /**
     * 바닐라 setupEncryption: 이 접속의 바이트를 암호로 바꾼다(FastLogin 처럼 로그인을 스스로 처리하는 플러그인). 진짜 접속은 서버 채널에,
     * 플러그인이 만든 연결은 자기 채널의 {@code "splitter"}·{@code "prepender"} 앞에 건다. 두 번째부터는 아무것도 하지 않는다(Paper).
     */
    public void setupEncryption(javax.crypto.SecretKey key) throws net.minecraft.util.CryptException {
        try {
            var server = furnaceWire();
            if (server != null) {
                server.encrypt(key);
            } else if (!encrypted) {
                encrypted = true;
                org.domi.furnace.compat.nms.NmsCiphers.install(channel.pipeline(), key);
            }
        } catch (java.security.GeneralSecurityException e) {
            throw new net.minecraft.util.CryptException(e);
        }
    }

    private int tickCount, sentPackets, receivedPackets;
    private float averageSentPackets, averageReceivedPackets;

    /**
     * 바닐라 tick: 처리자를 한 번 돌리고, 끊긴 연결이면 끊김을 마무리한다. 플러그인이 만든 연결을 스스로 돌릴 때 부른다 — 진짜 접속은 서버가 돌리므로
     * 처리자의 tick 이 할 일이 없다. 보낼 줄과 모아 내보내기는 서버 몫이라 여기서 하지 않는다. 로그인 처리자는 서버가 이미 돌린다.
     */
    public void tick() {
        if (packetListener instanceof TickablePacketListener l && !(l instanceof net.minecraft.server.network.ServerLoginPacketListenerImpl)) l.tick();
        if (!isConnected()) handleDisconnection();
        if (tickCount++ % 20 == 0) tickSecond();
    }

    /** 바닐라: 초당 평균을 옮긴다. */
    protected void tickSecond() {
        averageSentPackets = net.minecraft.util.Mth.lerp(0.75F, (float) sentPackets, averageSentPackets);
        averageReceivedPackets = net.minecraft.util.Mth.lerp(0.75F, (float) receivedPackets, averageReceivedPackets);
        sentPackets = 0;
        receivedPackets = 0;
    }

    /** 바닐라: 채널이 열려 있는가. */
    public boolean isConnected() { return channel != null && channel.isOpen(); }

    /** 바닐라: 채널이 아직 없는가(연결 중). */
    public boolean isConnecting() { return channel == null; }

    /** 바닐라: 초당 받은 패킷 평균. 가상 채널은 패킷 수를 세지 않아 0. */
    public float getAverageReceivedPackets() { return averageReceivedPackets; }

    /** 바닐라: 초당 보낸 패킷 평균. 가상 채널은 패킷 수를 세지 않아 0. */
    public float getAverageSentPackets() { return averageSentPackets; }

    /** 바닐라: 이 연결의 패킷 처리자. */
    public PacketListener getPacketListener() { return packetListener; }

    /** 바닐라: 처리자를 단다. */
    public void setListener(PacketListener listener) { this.packetListener = java.util.Objects.requireNonNull(listener, "packetListener"); }

    /**
     * 바닐라: 패킷을 보낸다. 바닐라처럼 {@code channel.eventLoop().execute(작업)} 로 올린다 — 패킷 라이브러리가 {@link #channel} 을 프록시로 바꿔 두었으면
     * 그 프록시가 작업 안의 패킷을 보고 바꾸거나 취소한 뒤 실행한다. 작업은 바닐라처럼 {@code channel.writeAndFlush(패킷)} 으로 파이프라인에 써서
     * (프록시가 "이미 처리함" 표시를 끈다) 끝 처리기({@link Sink})가 Furnace 패킷으로 바꿔 내보낸다. 아무도 {@link #channel} 을 바꾸지 않았으면
     * (라이브러리 없음) 작업 객체·파이프라인을 거치지 않고 바로 내보낸다(결과는 같다).
     * 변환·전송 오류는 바닐라 인코딩 오류가 아니라 호출한 플러그인에 그대로 던진다(UnsupportedNmsCall·IllegalArgumentException).
     * 플러그인 처리기가 달린 접속이면 바닐라처럼 네트워크 스레드에서 파이프라인을 지나 나간다(그때 오류는 던질 곳이 없어 경고로 남긴다).
     */
    public void send(Packet<?> packet) {
        if (packet == null) return;
        if (!(packetListener instanceof net.minecraft.server.network.ServerGamePacketListenerImpl l)) {
            if (wire == null) throw new UnsupportedNmsCall("Connection#send", "this connection has no server-side handler to send with");
            submit(packet, null);   // 게임에 들어가기 전 — 상태 조회·로그인 단계의 패킷
            return;
        }
        if (channel == virtual && !seesOutbound) {
            PacketDelivery.deliver(l.furnacePlayer(), packet);
            return;
        }
        submit(packet, null);
    }

    /**
     * 바닐라: 패킷을 보내고, 써지면 {@code listener.onSuccess()}, 못 써지면 {@code listener.onFailure()} 가 준 패킷(있으면)을 대신 보낸다.
     * 패킷 라이브러리가 보내기를 취소하면(작업이 패킷을 쓰지 않으면) 바닐라처럼 알림이 없다.
     */
    public void send(Packet<?> packet, PacketSendListener listener) {
        if (listener == null) {
            send(packet);
            return;
        }
        if (packet == null) return;
        if (!(packetListener instanceof net.minecraft.server.network.ServerGamePacketListenerImpl l)) {
            if (wire == null) throw new UnsupportedNmsCall("Connection#send", "this connection has no server-side handler to send with");
            submit(packet, listener);   // 게임에 들어가기 전 — 상태 조회·로그인 단계의 패킷
            return;
        }
        if (channel == virtual && !seesOutbound) {
            try {
                PacketDelivery.deliver(l.furnacePlayer(), packet);
            } catch (RuntimeException e) {
                Packet<?> fallback = listener.onFailure();
                if (fallback != null) PacketDelivery.deliver(l.furnacePlayer(), fallback);
                throw e;
            }
            listener.onSuccess();
            return;
        }
        submit(packet, listener);
    }

    /** 바닐라: 줄을 거치지 않고 바로 보내기. Furnace 는 줄에 세우지 않으므로 {@link #send(Packet, PacketSendListener)} 와 같다. */
    private void sendPacket(Packet<?> packet, PacketSendListener listener) { send(packet, listener); }

    /** Paper: {@code flush} 는 바로 내보낼지에 대한 귀띔 — 서버가 정한다. */
    private void sendPacket(Packet<?> packet, PacketSendListener listener, Boolean flush) { send(packet, listener); }

    /** 이 패킷을 이 연결에서 실제로 내보내는 작업. 패킷 라이브러리가 필드를 읽고 바꿀 수 있게 이름 있는 클래스·비 final 필드다. */
    private static final class Send implements Runnable {
        private final Connection connection;
        private Packet<?> packet;
        private final PacketSendListener listener;
        private final Thread caller = Thread.currentThread();

        Send(Connection connection, Packet<?> packet, PacketSendListener listener) {
            this.connection = connection;
            this.packet = packet;
            this.listener = listener;
        }

        @Override
        public void run() {
            Packet<?> p = packet;
            if (p == null) return;
            io.netty.channel.ChannelFuture f;
            SENDING.set(Boolean.TRUE);
            try {
                f = connection.channel.writeAndFlush(p);
            } finally {
                SENDING.remove();
            }
            if (listener != null) {   // 바닐라 doSendPacket: 결과에 따라 알림, 실패면 대신 보낼 패킷
                PacketSendListener l = listener;
                f.addListener(done -> {
                    if (done.isSuccess()) {
                        l.onSuccess();
                    } else {
                        Packet<?> fallback = l.onFailure();
                        if (fallback != null) connection.channel.writeAndFlush(fallback);
                    }
                });
            }
            // 끝 처리기는 그 자리에서 끝낸다 — 실패는 호출한 플러그인에 던진다(취소돼 아직 안 끝난 경우는 아무것도 안 한다)
            if (f.isDone() && !f.isSuccess()) {
                Throwable t = f.cause();
                if (t instanceof java.nio.channels.ClosedChannelException) return;   // 막 나간 플레이어 — 바닐라도 닫힌 접속에 보낸 것은 조용히 버린다
                if (Thread.currentThread() != caller) {   // 네트워크 스레드로 넘어왔다 — 던져도 받을 플러그인이 없다
                    warnWrite(p, t);
                    return;
                }
                if (t instanceof RuntimeException r) throw r;
                if (t instanceof Error e) throw e;
                throw new IllegalStateException(t);
            }
        }
    }

    /**
     * 호환 모듈 전용(ProtocolLib 다리 2b-2): Furnace 서버가 스스로 보내는 패킷(shim 으로 바꾼 것)을 패킷 라이브러리에 보여 준다. {@link #send} 와 같은 자리
     * ({@code channel.eventLoop().execute(작업)} → 작업이 {@code channel.writeAndFlush(패킷)})를 지나되 끝 처리기가 내보내지 않고 받아 둔다 —
     * 라이브러리 리스너가 바꿨으면 바꾼 패킷, 취소했으면 null 을 돌려준다. 라이브러리가 {@link #channel} 을 바꾸지 않았으면 그대로 돌려준다.
     * 가로채기는 이 스레드에서 그 자리에 끝난다(가상 채널의 이벤트 루프). 라이브러리가 작업을 나중으로 미루면(주 스레드로 되돌리기 등) 지금은 null 이다.
     */
    public Packet<?> compatIntercept(Packet<?> packet) {
        if (packet == null || channel == virtual) return packet;
        Capture c = new Capture(this, packet, null);
        VirtualChannel.executeDirect(channel.eventLoop(), c);
        c.closed = true;
        return c.ran ? c.result : null;
    }

    /** {@link #compatIntercept} 의 작업. 패킷 라이브러리가 필드를 읽고 바꿀 수 있게 이름 있는 클래스·비 final {@link Packet} 필드다(Send 와 같은 모양). */
    private static final class Capture implements Runnable {
        private final Connection connection;
        private Packet<?> packet;
        boolean ran;
        Packet<?> result;
        /** {@link #compatPass} 용: 끝에 닿은 것 전부(차례대로). {@link #compatIntercept} 는 null — 처음 닿은 하나만 {@link #result} 에 남는다. */
        final java.util.List<Packet<?>> seen;
        /** 받아 두기가 끝났다 — 라이브러리가 미뤘다가 이제 돌리면 보통 보내기처럼 내보낸다. */
        boolean closed;
        boolean unreadable;
        Throwable failure;

        Capture(Connection connection, Packet<?> packet, java.util.List<Packet<?>> seen) {
            this.connection = connection;
            this.packet = packet;
            this.seen = seen;
        }

        @Override
        public void run() {
            ran = true;
            Packet<?> p = packet;
            result = p;
            if (p == null) return;
            if (closed) {
                connection.channel.writeAndFlush(p);
                return;
            }
            // 바닐라처럼 채널에 써서(라이브러리의 "이미 처리함" 표시를 끈다) 끝 처리기가 받아 둔다
            Capture outer = CAPTURE.get();
            CAPTURE.set(this);
            try {
                if (seen == null) connection.channel.writeAndFlush(p);
                else org.domi.furnace.compat.thread.PrimaryThread.withoutMark(() -> failure = connection.channel.writeAndFlush(p).cause());   // 처리기는 Paper 처럼 네트워크 스레드로 돈다
            } finally {
                if (outer == null) CAPTURE.remove();
                else CAPTURE.set(outer);
            }
        }
    }

    /** 지금 이 스레드에서 받아 두는 중인 Capture(끝 처리기가 내보내는 대신 여기에 남긴다). */
    private static final ThreadLocal<Capture> CAPTURE = new ThreadLocal<>();

    /** 못 보낸 패킷을 한 번 경고한다 — 부른 플러그인을 알면 그 이름으로, 네트워크 스레드로 넘어와 모르면 패킷 종류로. */
    private static void warnWrite(Packet<?> packet, Throwable e) {
        if (NmsCaller.pluginName() != null) NmsCaller.warnOnce("channel-write", "compat.channel-write-failed", String.valueOf(e.getMessage()));
        else NmsCaller.warnOnceAs(packet.getClass().getSimpleName(), "netty-send", "compat.netty-send-failed", String.valueOf(e.getMessage()));
    }

    /** Send 작업이 쓰는 중인가(그 실패는 호출한 쪽으로 던지므로 끝 처리기가 따로 경고하지 않는다). */
    private static final ThreadLocal<Boolean> SENDING = new ThreadLocal<>();

    /**
     * 파이프라인 맨 앞(쓰기의 끝)의 처리기: 쓰기를 여기서 끝내 Netty 의 출력 버퍼·unsafe(한 스레드 전용)를 건드리지 않는다 — 여러 스레드가 같은 접속에 써도 안전하다.
     * {@link Packet} 은 Furnace 패킷으로 바꿔 내보내고({@link PacketDelivery}), 바이트(ProtocolLib 의 sendWirePacket 이 인코딩한 것)는 해제하고 실패로 알리며
     * 플러그인 이름으로 한 번 경고한다(Furnace 패킷 API 에 원본 바이트 보내기는 없다). flush 는 아래로 넘기지 않는다.
     */
    private final class Sink extends io.netty.channel.ChannelDuplexHandler {
        @Override
        public void write(ChannelHandlerContext ctx, Object msg, io.netty.channel.ChannelPromise promise) {
            Capture cap = CAPTURE.get();
            if (cap != null && cap.connection == Connection.this && msg instanceof Packet<?> captured) {   // 내보내지 않고 받아 둔다(compatIntercept·compatPass)
                if (cap.seen != null) {
                    cap.seen.add(captured);
                } else {
                    cap.result = captured;
                    CAPTURE.remove();   // 한 번만 — 리스너가 이 안에서 다른 패킷을 쓰면 그것은 보통대로 나간다
                }
                promise.trySuccess();
                return;
            }
            if (cap != null && cap.connection == Connection.this) cap.unreadable = true;   // 처리기가 패킷을 바이트 등으로 바꿨다 — 아래에서 경고하고 원래 것을 보낸다
            if (msg instanceof Packet<?> p && packetListener instanceof net.minecraft.server.network.ServerGamePacketListenerImpl l) {
                try {
                    deliver(l, p);
                    promise.trySuccess();
                } catch (RuntimeException | Error e) {
                    promise.tryFailure(e);
                    if (SENDING.get() == null) warnWrite(p, e);
                }
                return;
            }
            if (msg instanceof Packet<?> p && wire != null) {
                writeBeforePlay(p, promise);
                return;
            }
            boolean bytes = msg instanceof io.netty.buffer.ByteBuf;
            io.netty.util.ReferenceCountUtil.release(msg);
            String what = bytes ? "a byte wire packet (ProtocolLib sendWirePacket etc.)" : "a value that is not a packet: " + (msg == null ? "null" : msg.getClass().getName());
            promise.tryFailure(new UnsupportedNmsCall("Channel#write", what + " is not supported yet - use the Furnace packet API (docs/api/packets.md)"));
            NmsCaller.warnOnce(bytes ? "wire-packet" : "channel-write-other", bytes ? "compat.channel-write-wire" : "compat.channel-write-other", msg == null ? "null" : msg.getClass().getName());
        }

        @Override
        public void close(ChannelHandlerContext ctx, io.netty.channel.ChannelPromise promise) {
            if (wire == null || wire.isClosed()) {
                ctx.close(promise);
                return;
            }
            virtual.closeFuture().addListener(f -> promise.trySuccess());   // 진짜 접속이 닫히면 이 채널도 닫힌다
            wire.close();
        }

        @Override
        public void flush(ChannelHandlerContext ctx) {
            // 쓰기는 write 에서 끝났다 — 출력 버퍼가 없으므로 flush 할 것이 없다
        }
    }

    /**
     * 호환 모듈 전용(ProtocolLib 다리 2b-3): 클라이언트가 보낸 패킷(shim 으로 바꾼 것)을 패킷 라이브러리에 보여 준다. 바닐라처럼 파이프라인 머리에서 읽혀
     * ({@code fireChannelRead}) 라이브러리의 받는 처리기({@code "decoder"} 뒤)를 지나 {@link #read} 에 닿으면 그 패킷을 돌려준다 — 리스너가 바꿨으면 바꾼 것,
     * 취소했으면 null. 라이브러리가 {@link #channel} 을 바꾸지 않았으면(주입 안 됨) 그대로 돌려준다. 가로채기는 이 스레드에서 그 자리에 끝난다.
     * 라이브러리가 패킷을 나중으로 미루면(주 스레드로 되돌리기 등) 지금은 null 이고, 나중에 {@link #read} 에 닿을 때 서버에 넣는다.
     */
    public Packet<?> compatReceive(Packet<?> packet) {
        if (packet == null || channel == virtual) return packet;
        Receive r = new Receive(this, null);
        receiveInto(r, packet);
        return r.reached ? r.result : null;
    }

    /** {@link #compatReceive} 가 받아 둔 것. */
    private static final class Receive {
        final Connection connection;
        /** {@link #compatPassInbound} 용: 닿은 것 전부. {@link #compatReceive} 는 null — 처음 닿은 하나만 {@link #result} 에 남는다. */
        final java.util.List<Packet<?>> seen;
        boolean reached;
        Packet<?> result;
        Throwable failure;

        Receive(Connection connection, java.util.List<Packet<?>> seen) {
            this.connection = connection;
            this.seen = seen;
        }
    }

    /** 지금 이 스레드에서 받아 두는 중인 Receive(파이프라인 끝 {@link #read} 가 서버에 넣는 대신 여기에 남긴다). */
    private static final ThreadLocal<Receive> RECEIVE = new ThreadLocal<>();

    /**
     * 바닐라 {@code channelRead0} 에 해당(ProtocolLib 은 이름을 read 로 찾는다): 받은 패킷을 서버에 넘긴다.
     * {@link #compatReceive} 가 파이프라인으로 읽힌 패킷이면 받아 두고(그 결과를 Furnace 패킷 리스너가 쓴다), 그 밖(라이브러리 {@code receiveClientPacket} 이
     * {@code read(null, 패킷)} 으로 부른 것, 라이브러리가 나중으로 미뤘다가 보낸 것)은 Furnace 패킷으로 바꿔 클라이언트가 보낸 것처럼 서버에 넣는다
     * ({@code PacketService.receive} — Furnace 패킷 리스너도 본다, 라이브러리에는 다시 보이지 않는다). 바꿀 수 없는 패킷은 까닭을 밝혀 던진다.
     */
    public void read(ChannelHandlerContext ctx, Packet<?> packet) {
        Receive r = RECEIVE.get();
        if (r != null && r.connection == this && ctx != null && r.seen != null) {
            if (packet != null) r.seen.add(packet);
            return;
        }
        if (r != null && r.connection == this && ctx != null && !r.reached) {
            r.reached = true;   // 한 번만 — 그 뒤 이 스레드에서 읽히는 것(리스너가 넣는 다른 패킷 등)은 보통대로 서버에 간다
            r.result = packet;
            return;
        }
        if (packet == null) return;
        if (wire != null && !(packetListener instanceof net.minecraft.server.network.ServerGamePacketListenerImpl && wire.server().stage() == Stage.PLAY)) {
            toServer(packet);
            return;
        }
        if (!(packetListener instanceof net.minecraft.server.network.ServerGamePacketListenerImpl l)) {
            throw new UnsupportedNmsCall("Connection#read", "this connection has no server-side handler to read with");
        }
        org.domi.furnace.api.Furnace.server().packets().receive(l.furnacePlayer(), org.domi.furnace.compat.nms.ServerboundBridge.toFurnace(packet));
    }

    /** 바닐라 {@code channelRead0}: 받은 패킷을 {@link #read} 로. */
    @Override
    protected void channelRead0(ChannelHandlerContext ctx, Packet<?> packet) {
        read(ctx, packet);
    }

    /** 패킷이 아닌 것은 놓아 준다(상위의 형식 거름·자동 해제 대신 — 가상 채널은 패킷 객체만 흘린다). */
    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) {
        if (msg instanceof Packet<?> p) channelRead0(ctx, p);
        else io.netty.util.ReferenceCountUtil.release(msg);
    }

    /** 바닐라: 이유를 보여 주며 끊는다. */
    public void disconnect(Component reason) {
        disconnectedReason = reason;
        if (packetListener instanceof net.minecraft.server.network.ServerGamePacketListenerImpl l) l.disconnect(reason);
        // 로그인 처리자는 끊기 전에 알림 패킷을 보낸다 — 그것이 나간 뒤에 닫는다
        else if (wire != null && packetListener instanceof net.minecraft.server.network.ServerLoginPacketListenerImpl) wire.execute(() -> wire.execute(wire::close));
        else if (wire != null) wire.close();   // 게임에 들어가기 전 — 이유를 보여 줄 서버 쪽 처리자가 아직 없다
    }

    /** 호환 모듈 전용: 이쪽에서 이벤트 없이 끊을 때 까닭을 남긴다. */
    public void compatDisconnectedReason(Component reason) { this.disconnectedReason = reason; }

    private volatile Component disconnectedReason;

    /** 바닐라: 끊긴 까닭. 연결돼 있고 이쪽에서 끊은 적이 없으면 null, 상대가 닫았으면 endOfStream. 한 번 만들면 같은 객체. */
    public synchronized Component getDisconnectedReason() {
        boolean left = packetListener instanceof net.minecraft.server.network.ServerGamePacketListenerImpl l && org.domi.furnace.compat.nms.NmsServerFields.processedDisconnect(l);
        if (disconnectedReason == null && (closed || left || !isConnected())) disconnectedReason = Component.translatable("disconnect.endOfStream");
        return disconnectedReason;
    }

    /**
     * 바닐라 handleDisconnection: 서버 연결의 끊김은 서버가 한 번만 처리한다. 채널이 닫혔는데 아직 퇴장하지 않았으면 그 퇴장을 지금 한다
     * (Paper 몸통을 돌리면 퇴장이 두 번 난다).
     */
    public void handleDisconnection() {
        if (isConnected()) return;
        if (packetListener instanceof net.minecraft.server.network.ServerGamePacketListenerImpl l) {
            CompatInternals.get().lifecycle().leave(l.furnacePlayer(), null, null, true);
        }
    }

    /** 호환 모듈 전용: 접속이 끝났다 — 가상 채널을 닫는다(패킷 라이브러리가 자기 처리기·프록시를 걷는다). */
    public void disconnected() {
        synchronized (this) {
            closed = true;
            seesOutbound = false;
            seesInbound = false;
            if (virtual.loop() instanceof TapLoop tapped) {
                tapped.net.tap(null);
                virtual.loop(wire);
            }
        }
        virtual.disconnected();
    }
}

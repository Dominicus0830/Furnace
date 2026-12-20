package net.minecraft.network;

import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import org.domi.furnace.compat.nms.NmsCaller;
import org.domi.furnace.compat.nms.PacketDelivery;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;
import org.domi.furnace.compat.nms.VirtualChannel;

/**
 * 연결 shim(Mojang 이름, N3 2단계 → ProtocolLib 다리 2b): 바닐라 {@code Connection} 의 이름·모양과, 패킷 라이브러리가 끼어드는 두 자리.
 * <p>
 * {@link #channel} 은 이 접속의 <b>가상 채널</b>({@link VirtualChannel})이다 — 접속이 붙어 있는 동안 활성이고, 파이프라인에는 바닐라와 같은 이름의
 * {@code "decoder"}·{@code "encoder"}(단계를 알리는 자리)와 이 연결({@code "packet_handler"})이 있다. 패킷 라이브러리(ProtocolLib)는 이 필드를 자기 프록시 채널로
 * 갈아 끼우고, {@link #send} 가 {@code channel.eventLoop().execute(…)} 로 올리는 작업 안의 패킷을 보고 바꾸거나 취소한다(바닐라와 같은 자리).
 * 작업이 실행되면 패킷이 파이프라인에 쓰이고(플러그인이 {@code channel.writeAndFlush(패킷)} 으로 직접 써도 같다) 끝 처리기가 Furnace 패킷으로 바꿔 내보낸다.
 * Furnace 가 스스로 보내는 패킷(채팅·엔티티 등)은 {@link #compatIntercept} 로 같은 자리를 지난다(2b-2). 클라이언트가 보낸 패킷은 {@link #compatReceive} 로
 * 바닐라처럼 파이프라인 머리에서 읽혀 {@code "decoder"} 뒤의 라이브러리 처리기를 지나 {@link #read} 에 닿는다(2b-3).
 */
public class Connection extends SimpleChannelInboundHandler<Packet<?>> {

    /** 바닐라: 이 연결의 Netty 채널(패킷 라이브러리가 갈아 끼울 수 있게 비정적·비 final). */
    public Channel channel;

    /** 바닐라(Paper 가 더한 칸들 포함): 이 접속의 먼 쪽 주소 — {@link #getRemoteAddress}·{@link #getLoggableAddress} 가 읽을 때마다 접속한 플레이어의 주소로 맞춘다. */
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

    /** Paper: 접속자가 핸드셰이크에서 보낸 서버 주소. 이 shim 은 핸드셰이크를 거치지 않아 null. */
    public java.lang.String hostname;

    /** Paper: 접속자 클라이언트의 프로토콜 번호(핸드셰이크 값). */
    public int protocolVersion;

    /** Paper: 핸드셰이크의 가상 호스트. */
    public java.net.InetSocketAddress virtualHost;

    /** Paper: HAProxy 프로토콜이 알려 준 원래 주소. 없으면 null. */
    public java.net.SocketAddress haProxyAddress;

    private final PacketListener packetListener;
    private final VirtualChannel virtual;

    /** 호환 모듈 전용. */
    protected Connection() { this(null); }

    /** 호환 모듈 전용: 이 연결을 쓰는 서버 쪽 처리자. */
    public Connection(PacketListener packetListener) {
        this.packetListener = packetListener;
        if (packetListener instanceof net.minecraft.server.network.ServerCommonPacketListenerImpl l) {
            this.virtual = new VirtualChannel(l::isAcceptingMessages, () -> l.furnacePlayer().address());
        } else {
            // 서버 쪽 처리자가 없는 연결(시험·자리표시) — 붙어 있지 않은 채널
            this.virtual = new VirtualChannel(() -> false, () -> null);
        }
        this.channel = virtual;
        virtual.pipeline().addLast("furnace_sink", new Sink());   // 쓰기의 끝 — 아래 Sink
        virtual.pipeline().addLast("decoder", new PacketDecoder<>(ProtocolInfos.SERVERBOUND));
        virtual.pipeline().addLast("encoder", new PacketEncoder<>(ProtocolInfos.CLIENTBOUND));
        virtual.pipeline().addLast("packet_handler", this);
    }

    /** 바닐라: 이 연결이 받는 방향. */
    public PacketFlow getReceiving() { return PacketFlow.SERVERBOUND; }

    /** 바닐라: 이 연결이 보내는 방향(받는 방향의 반대). */
    public PacketFlow getSending() { return PacketFlow.CLIENTBOUND; }

    /** 바닐라(Paper): 접속한 플레이어. 게임 처리자면 그 플레이어, 아니면 공통 처리자의 Bukkit 플레이어의 핸들(없으면 null). */
    public final net.minecraft.server.level.ServerPlayer getPlayer() {
        if (packetListener instanceof net.minecraft.server.network.ServerGamePacketListenerImpl g) return g.getPlayer();
        return null;
    }

    /** 바닐라(Paper): 먼 쪽 주소. 접속한 플레이어의 주소로 맞춘 값. */
    public java.net.SocketAddress getRemoteAddress() {
        refreshAddress();
        return address;
    }

    /** 바닐라: 로그에 쓸 주소 — 주소가 없으면 "local", {@code logIps} 가 거짓이면 "IP hidden". */
    public String getLoggableAddress(boolean logIps) {
        refreshAddress();
        return address == null ? "local" : (logIps ? address.toString() : "IP hidden");
    }

    private void refreshAddress() {
        if (packetListener instanceof net.minecraft.server.network.ServerCommonPacketListenerImpl l) {
            java.net.SocketAddress a = l.furnacePlayer().address();
            if (a != null) address = a;
        }
    }

    /** 바닐라: 같은 프로세스 안(메모리) 연결인가 — 이 연결은 늘 아니다. */
    public boolean isMemoryConnection() { return false; }

    /** 바닐라: 암호화됐는가. 가상 채널은 바이트를 만들지 않아 아니다. */
    public boolean isEncrypted() { return false; }

    /** 바닐라: 채널이 열려 있는가. */
    public boolean isConnected() { return channel != null && channel.isOpen(); }

    /** 바닐라: 채널이 아직 없는가(연결 중). */
    public boolean isConnecting() { return channel == null; }

    /** 바닐라: 초당 받은 패킷 평균. 가상 채널은 패킷 수를 세지 않아 0. */
    public float getAverageReceivedPackets() { return 0.0F; }

    /** 바닐라: 초당 보낸 패킷 평균. 가상 채널은 패킷 수를 세지 않아 0. */
    public float getAverageSentPackets() { return 0.0F; }

    /** 바닐라: 이 연결의 패킷 처리자. */
    public PacketListener getPacketListener() { return packetListener; }

    /**
     * 바닐라: 패킷을 보낸다. 바닐라처럼 {@code channel.eventLoop().execute(작업)} 로 올린다 — 패킷 라이브러리가 {@link #channel} 을 프록시로 바꿔 두었으면
     * 그 프록시가 작업 안의 패킷을 보고 바꾸거나 취소한 뒤 실행한다. 작업은 바닐라처럼 {@code channel.writeAndFlush(패킷)} 으로 파이프라인에 써서
     * (프록시가 "이미 처리함" 표시를 끈다) 끝 처리기({@link Sink})가 Furnace 패킷으로 바꿔 내보낸다. 아무도 {@link #channel} 을 바꾸지 않았으면
     * (라이브러리 없음) 작업 객체·파이프라인을 거치지 않고 바로 내보낸다(결과는 같다).
     * 변환·전송 오류는 바닐라 인코딩 오류가 아니라 호출한 플러그인에 그대로 던진다(UnsupportedNmsCall·IllegalArgumentException).
     */
    public void send(Packet<?> packet) {
        if (packet == null) return;
        if (!(packetListener instanceof net.minecraft.server.network.ServerCommonPacketListenerImpl l)) {
            throw new UnsupportedNmsCall("Connection#send", "this connection has no server-side handler to send with");
        }
        if (channel == virtual) {
            PacketDelivery.deliver(l.furnacePlayer(), packet);
            return;
        }
        channel.eventLoop().execute(new Send(this, packet, null));
    }

    /** 바닐라: 보내고 결과를 알린다({@link #send(Packet, PacketSendListener, boolean)}). */
    public void send(Packet<?> packet, PacketSendListener listener) { send(packet, listener, true); }

    /**
     * 바닐라: 패킷을 보내고, 써지면 {@code listener.onSuccess()}, 못 써지면 {@code listener.onFailure()} 가 준 패킷(있으면)을 대신 보낸다.
     * {@code flush} 는 바닐라에서 소켓 비우기를 미루는 힌트다 — Furnace 는 서버 묶음 규칙으로 내보내므로 패킷과 순서는 같다.
     * 패킷 라이브러리가 보내기를 취소하면(작업이 패킷을 쓰지 않으면) 바닐라처럼 알림이 없다.
     */
    public void send(Packet<?> packet, PacketSendListener listener, boolean flush) {
        if (listener == null) {
            send(packet);
            return;
        }
        if (packet == null) return;
        if (!(packetListener instanceof net.minecraft.server.network.ServerCommonPacketListenerImpl l)) {
            throw new UnsupportedNmsCall("Connection#send", "this connection has no server-side handler to send with");
        }
        if (channel == virtual) {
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
        channel.eventLoop().execute(new Send(this, packet, listener));
    }

    /** 이 패킷을 이 연결에서 실제로 내보내는 작업. 패킷 라이브러리가 필드를 읽고 바꿀 수 있게 이름 있는 클래스·비 final 필드다. */
    private static final class Send implements Runnable {
        private final Connection connection;
        private Packet<?> packet;
        private final PacketSendListener listener;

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
        Capture c = new Capture(this, packet);
        channel.eventLoop().execute(c);
        return c.ran ? c.result : null;
    }

    /** {@link #compatIntercept} 의 작업. 패킷 라이브러리가 필드를 읽고 바꿀 수 있게 이름 있는 클래스·비 final {@link Packet} 필드다(Send 와 같은 모양). */
    private static final class Capture implements Runnable {
        private final Connection connection;
        private Packet<?> packet;
        boolean ran;
        Packet<?> result;

        Capture(Connection connection, Packet<?> packet) {
            this.connection = connection;
            this.packet = packet;
        }

        @Override
        public void run() {
            ran = true;
            Packet<?> p = packet;
            result = p;
            if (p == null) return;
            // 바닐라처럼 채널에 써서(라이브러리의 "이미 처리함" 표시를 끈다) 끝 처리기가 받아 둔다
            CAPTURE.set(this);
            try {
                connection.channel.writeAndFlush(p);
            } finally {
                CAPTURE.remove();
            }
        }
    }

    /** 지금 이 스레드에서 받아 두는 중인 Capture(끝 처리기가 내보내는 대신 여기에 남긴다). */
    private static final ThreadLocal<Capture> CAPTURE = new ThreadLocal<>();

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
            if (cap != null && msg instanceof Packet<?> captured) {   // 내보내지 않고 받아 둔다(compatIntercept)
                cap.result = captured;
                CAPTURE.remove();   // 한 번만 — 리스너가 이 안에서 다른 패킷을 쓰면 그것은 보통대로 나간다
                promise.trySuccess();
                return;
            }
            if (msg instanceof Packet<?> p && packetListener instanceof net.minecraft.server.network.ServerCommonPacketListenerImpl l) {
                try {
                    PacketDelivery.deliver(l.furnacePlayer(), p);
                    promise.trySuccess();
                } catch (RuntimeException | Error e) {
                    promise.tryFailure(e);
                    if (SENDING.get() == null) {
                        NmsCaller.warnOnce("channel-write", "compat.channel-write-failed", String.valueOf(e.getMessage()));
                    }
                }
                return;
            }
            boolean bytes = msg instanceof io.netty.buffer.ByteBuf;
            io.netty.util.ReferenceCountUtil.release(msg);
            String what = bytes ? "a byte wire packet (ProtocolLib sendWirePacket etc.)" : "a value that is not a packet: " + (msg == null ? "null" : msg.getClass().getName());
            promise.tryFailure(new UnsupportedNmsCall("Channel#write", what + " is not supported yet - use the Furnace packet API (docs/api/packets.md)"));
            NmsCaller.warnOnce(bytes ? "wire-packet" : "channel-write-other", bytes ? "compat.channel-write-wire" : "compat.channel-write-other", msg == null ? "null" : msg.getClass().getName());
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
        Receive r = new Receive();
        Receive outer = RECEIVE.get();   // 리스너 안에서 넣은 패킷이 그 자리에서 다시 받기를 부를 때 바깥 것을 지킨다
        RECEIVE.set(r);
        try {
            virtual.pipeline().fireChannelRead(packet);
        } finally {
            if (outer == null) RECEIVE.remove();
            else RECEIVE.set(outer);
        }
        return r.reached ? r.result : null;
    }

    /** {@link #compatReceive} 가 받아 둔 것. */
    private static final class Receive {
        boolean reached;
        Packet<?> result;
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
        if (r != null && ctx != null && !r.reached) {
            r.reached = true;   // 한 번만 — 그 뒤 이 스레드에서 읽히는 것(리스너가 넣는 다른 패킷 등)은 보통대로 서버에 간다
            r.result = packet;
            return;
        }
        if (packet == null) return;
        if (!(packetListener instanceof net.minecraft.server.network.ServerCommonPacketListenerImpl l)) {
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
        if (packetListener instanceof net.minecraft.server.network.ServerCommonPacketListenerImpl l) l.disconnect(reason);
    }

    /** 호환 모듈 전용: 접속이 끝났다 — 가상 채널을 닫는다(패킷 라이브러리가 자기 처리기·프록시를 걷는다). */
    public void disconnected() { virtual.disconnected(); }

    /** 호환 모듈 전용: 단계·방향 표(파이프라인의 인코더·디코더가 들고 있다). */
    private static final class ProtocolInfos {
        static final ProtocolInfo<PacketListener> SERVERBOUND = org.domi.furnace.compat.nms.ShimProtocols.<PacketListener>unbound(ConnectionProtocol.PLAY, PacketFlow.SERVERBOUND).bind(b -> b);
        static final ProtocolInfo<PacketListener> CLIENTBOUND = org.domi.furnace.compat.nms.ShimProtocols.<PacketListener>unbound(ConnectionProtocol.PLAY, PacketFlow.CLIENTBOUND).bind(b -> b);

        private ProtocolInfos() {}
    }
}

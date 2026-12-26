package net.minecraft.network;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import io.netty.handler.codec.MessageToByteEncoder;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;

/**
 * 패킷 인코더 shim(Mojang 이름, ProtocolLib 다리 2b). 파이프라인의 {@code "encoder"} 자리 — 패킷 라이브러리가 "이 연결의 지금 단계"를 찾는 데 쓴다
 * (채널의 {@link Connection#ATTRIBUTE_PROTOCOL}). 바닐라와 같이 {@code MessageToByteEncoder<Packet<?>>} 를 잇되,
 * 쓰기({@link #write})는 바이트로 바꾸지 않고 패킷 객체 그대로 다음 처리기({@code Sink})에 넘긴다 — 소켓에 나가는 바이트는 서버가 만든다.
 * 플러그인이 직접 부르는 {@link #encode} 는 바닐라와 같은 바이트를 쓴다.
 */
public class PacketEncoder extends MessageToByteEncoder<Packet<?>> {

    private final PacketFlow flow;

    public PacketEncoder(PacketFlow side) { this.flow = side; }

    /** 이 아래(소켓 쪽)에 바이트를 기다리는 플러그인 처리기가 있다 — 패킷 객체를 받으면 깨지므로 끝 처리기로 바로 넘긴다({@link Connection}). */
    volatile boolean skipByteHandlers;

    /** 패킷 바이트가 지나는 접속인가 — 패킷 객체만 끝 처리기로 바로 넘기고(서버가 인코딩한 뒤 바이트로 다시 지난다) 바이트는 아래 처리기로 흘린다. */
    volatile boolean bytesFlow;

    @Override
    public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
        if (bytesFlow ? msg instanceof Packet<?> : skipByteHandlers) {
            ChannelHandlerContext sink = ctx.pipeline().context(Connection.SINK);
            if (sink != null && sink.handler() instanceof io.netty.channel.ChannelOutboundHandler h) {
                h.write(sink, msg, promise);
                return;
            }
        }
        ctx.write(msg, promise);
    }

    /** Paper: 나눠 보낼 길이 있어도 넘을 수 없는 크기. */
    private static final int MAX_PACKET_SIZE = 8388608;

    /** 바닐라·Paper 와 같이 번호와 본문을 쓴다. 건너뛸 수 있는 패킷의 실패는 {@link SkipPacketException}. */
    @Override
    protected void encode(ChannelHandlerContext ctx, Packet<?> packet, ByteBuf out) throws Exception {
        ConnectionProtocol protocol = ctx.channel().attr(Connection.ATTRIBUTE_PROTOCOL).get();
        if (protocol == null) throw new RuntimeException("ConnectionProtocol unknown: " + packet);
        int id = protocol.getPacketId(flow, packet);
        if (id == ConnectionProtocol.NOT_REGISTERED) throw new java.io.IOException("Can't serialize unregistered packet");
        FriendlyByteBuf buf = new FriendlyByteBuf(out);
        buf.writeVarInt(id);
        try {
            packet.write(buf);
        } catch (Throwable t) {
            if (packet.isSkippable()) throw new SkipPacketException(t);
            throw t;
        }
        int length = buf.readableBytes();
        if (length > MAX_PACKET_SIZE) throw new PacketTooLargeException(packet, length);
    }

    /** Paper: 클라이언트가 받을 수 없는 크기. */
    public static class PacketTooLargeException extends RuntimeException {

        private final Packet<?> packet;

        PacketTooLargeException(Packet<?> packet, int packetLength) {
            super("PacketTooLarge - " + packet.getClass().getSimpleName() + " is " + packetLength + ". Max is " + MAX_PACKET_SIZE);
            this.packet = packet;
        }

        public Packet<?> getPacket() { return packet; }
    }
}

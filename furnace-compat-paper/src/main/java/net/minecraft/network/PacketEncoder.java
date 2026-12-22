package net.minecraft.network;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import io.netty.handler.codec.MessageToByteEncoder;
import net.minecraft.network.protocol.Packet;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;

/**
 * 패킷 인코더 shim(Mojang 이름, ProtocolLib 다리 2b). 파이프라인의 {@code "encoder"} 자리 — 실제 바이트 변환은 하지 않고(Furnace 가 패킷을 직접 쓴다)
 * 패킷 라이브러리가 "이 연결의 지금 단계"를 찾는 데만 쓰인다(ProtocolLib: 이 클래스의 {@link ProtocolInfo} 필드 → {@code id()}).
 * 바닐라와 같이 {@code MessageToByteEncoder<Packet<T>>} 를 잇되, 쓰기는 상위가 바이트로 바꾸지 않고 패킷 객체 그대로 다음 처리기({@code Sink})에 넘긴다.
 */
public class PacketEncoder<T extends PacketListener> extends MessageToByteEncoder<Packet<T>> {

    private final ProtocolInfo<T> protocolInfo;

    public PacketEncoder(ProtocolInfo<T> protocolInfo) { this.protocolInfo = protocolInfo; }

    /** 호환 모듈 전용. */
    public ProtocolInfo<T> protocolInfoForCompat() { return protocolInfo; }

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

    @Override
    protected void encode(ChannelHandlerContext ctx, Packet<T> packet, ByteBuf out) {
        throw new UnsupportedNmsCall("PacketEncoder#encode", "Furnace writes packet objects itself; this encoder only marks the connection state");
    }
}

package net.minecraft.network;

import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.ByteToMessageDecoder;
import java.util.List;
import io.netty.channel.ChannelHandlerContext;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;

/**
 * 패킷 디코더 shim(Mojang 이름, ProtocolLib 다리 2b). {@link PacketEncoder} 와 같다 — 파이프라인의 {@code "decoder"} 자리, 단계를 알리는 용도다.
 * 바닐라와 같이 {@code ByteToMessageDecoder} 를 잇는다: 가상 채널은 바이트가 아니라 패킷 객체만 흘리고 이 처리기는 바이트가 아닌 메시지를 그대로 넘기므로
 * (상위 {@code channelRead} 의 몫) 동작은 그대로다. 바이트 해석({@link #decode})은 Furnace 가 와이어를 직접 읽으므로 지원하지 않는다.
 */
public class PacketDecoder<T extends PacketListener> extends ByteToMessageDecoder {

    private final ProtocolInfo<T> protocolInfo;

    public PacketDecoder(ProtocolInfo<T> protocolInfo) { this.protocolInfo = protocolInfo; }

    /** 패킷 바이트가 지나는 접속이면 진짜 채널과 잇는 처리기 — 플러그인 처리기를 지난 본문을 서버에 넘긴다(해석은 서버가 한다). */
    volatile org.domi.furnace.compat.nms.WireLink wire;

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
        org.domi.furnace.compat.nms.WireLink w = wire;
        if (w != null && msg instanceof ByteBuf) w.toServer(msg);
        else super.channelRead(ctx, msg);
    }

    /** 호환 모듈 전용. */
    public ProtocolInfo<T> protocolInfoForCompat() { return protocolInfo; }

    @Override
    protected void decode(ChannelHandlerContext ctx, ByteBuf in, List<Object> out) {
        throw new UnsupportedNmsCall("PacketDecoder#decode", "Furnace reads the wire itself; this decoder only marks the connection state");
    }
}

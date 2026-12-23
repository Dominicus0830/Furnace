package net.minecraft.network;

import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.ByteToMessageDecoder;
import java.io.IOException;
import java.util.List;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.protocol.Packet;
import org.domi.furnace.compat.nms.NmsPacketCodecs;

/**
 * 패킷 디코더 shim(Mojang 이름, ProtocolLib 다리 2b). {@link PacketEncoder} 와 같다 — 파이프라인의 {@code "decoder"} 자리, 단계를 알리는 용도다.
 * 바닐라와 같이 {@code ByteToMessageDecoder} 를 잇는다: 가상 채널은 바이트가 아니라 패킷 객체만 흘리고 이 처리기는 바이트가 아닌 메시지를 그대로 넘기므로
 * (상위 {@code channelRead} 의 몫) 동작은 그대로다. 소켓에서 온 바이트는 서버가 읽는다. 플러그인이 직접 부르거나 바이트를 흘려 넣으면 {@link #decode} 가
 * 바닐라와 같이 패킷으로 읽는다.
 */
public class PacketDecoder<T extends PacketListener> extends ByteToMessageDecoder {

    /** 바닐라에서는 단계마다 처리기를 새로 만든다. 여기서는 한 처리기가 {@link Connection} 이 알려 주는 단계를 따라간다. */
    volatile ProtocolInfo<T> protocolInfo;

    public PacketDecoder(ProtocolInfo<T> protocolInfo) { this.protocolInfo = protocolInfo; }

    /** 패킷 바이트가 지나는 접속이면 그 연결 — 플러그인 처리기를 지난 본문을 서버에 넘긴다(뒤에 패킷 객체를 보는 처리기가 있으면 풀어서 보인다). */
    volatile Connection wired;

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
        Connection c = wired;
        if (c != null && msg instanceof ByteBuf body) c.compatDecoded(ctx, body);
        else super.channelRead(ctx, msg);
    }

    /** 호환 모듈 전용. */
    public ProtocolInfo<T> protocolInfoForCompat() { return protocolInfo; }

    /** 바닐라와 같이 번호와 본문을 읽는다. 본문 뒤에 남는 바이트가 있으면 바닐라와 같은 글로 던진다. 단계 바꾸기는 하지 않는다(서버가 한다). */
    @Override
    protected void decode(ChannelHandlerContext ctx, ByteBuf in, List<Object> out) throws Exception {
        if (in.readableBytes() == 0) return;
        Packet<? super T> packet = protocolInfo.codec().decode(in);
        int extra = in.readableBytes();
        if (extra > 0) {
            var type = NmsPacketCodecs.typeOf(packet);
            throw new IOException("Packet " + protocolInfo.id().id() + "/" + type + " (" + packet.getClass().getSimpleName() + ") was larger than I expected, found "
                    + extra + " bytes extra whilst reading packet " + type);
        }
        out.add(packet);
    }
}

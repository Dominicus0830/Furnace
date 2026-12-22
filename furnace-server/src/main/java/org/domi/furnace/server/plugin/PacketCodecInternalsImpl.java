// api.internal.PacketCodecInternals 의 서버 쪽 구현(호환 어댑터 전용 다리) — 서버가 쓰는 패킷 코덱을 그대로 부른다.
package org.domi.furnace.server.plugin;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.util.Objects;
import java.util.function.Supplier;
import org.domi.furnace.api.internal.PacketCodecInternals;
import org.domi.furnace.api.packet.Packet;
import org.domi.furnace.api.packet.PacketDirection;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.server.plugin.packet.ProtocolCodec;

final class PacketCodecInternalsImpl implements PacketCodecInternals {

    private final Supplier<ProtocolCodec> codec;

    PacketCodecInternalsImpl(Supplier<ProtocolCodec> codec) { this.codec = codec; }

    @Override
    public Encoded encode(Packet packet) {
        ByteBuf out = Unpooled.buffer();
        int id = codec.get().encode(Objects.requireNonNull(packet, "packet"), out);
        return new Encoded(id, ByteBufUtil.getBytes(out));
    }

    private static PacketType<?> type(ProtocolCodec c, PacketDirection direction, int id) {
        return direction == PacketDirection.CLIENTBOUND ? c.clientboundType(id) : c.serverboundType(id);
    }

    @Override
    public boolean readable(PacketDirection direction, int id) {
        ProtocolCodec c = codec.get();
        PacketType<?> t = type(c, direction, id);
        return t != null && c.readable(t);
    }

    @Override
    public Decoded decode(PacketDirection direction, int id, byte[] body) {
        ProtocolCodec c = codec.get();
        PacketType<?> t = type(c, direction, id);
        if (t == null) throw new IllegalArgumentException("unknown packet id " + id + " (" + direction + ")");
        if (!c.readable(t)) throw new IllegalArgumentException("the content of " + t + " cannot be read by this server version");
        ByteBuf in = Unpooled.wrappedBuffer(body);
        Packet packet = c.decode(t, id, in);
        return new Decoded(packet, in.readerIndex());
    }
}

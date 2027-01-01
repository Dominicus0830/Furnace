// 바닐라 번들(ClientboundBundlePacket) 하나: 구분자 사이에 넣을 패킷들과, 그것을 프레임까지 만든 바이트. 같은 번들을 여러 사람에게 보내면
// 바이트를 한 번만 만들어 나눠 쓴다(한곳에 모인 N 명이 서로를 볼 때 N² 번 만들지 않게). 바이트는 연결별 파이프라인이 만드는 것과 같다.
package org.domi.furnace.server.net.io;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.play.BundleDelimiter;

public final class PacketBundle {

    private record Frames(int threshold, int level, byte[] bytes) {}

    private final List<Packet> packets;
    private volatile Frames frames;

    /** 패킷들은 바뀌지 않는 값이어야 한다(여러 이벤트 루프가 읽는다). */
    public PacketBundle(List<? extends Packet> packets) { this.packets = List.copyOf(packets); }

    public List<Packet> packets() { return packets; }

    /** 구분자부터 구분자까지의 프레임(길이·압축 표시 포함). compressor 는 그 연결의 압축 단계(없으면 null) — 그 연결의 이벤트 루프에서 부른다. */
    byte[] frames(CompressionEncoder compressor) {
        int threshold = compressor == null ? -1 : compressor.threshold();
        int level = compressor == null ? 0 : compressor.level();
        Frames f = frames;
        if (f != null && f.threshold == threshold && f.level == level) return f.bytes;
        ByteBuf out = Unpooled.buffer(512), one = Unpooled.buffer(256);   // 힙 버퍼 — 놓지 않아도 새지 않는다
        delimiter(out, compressor);
        for (Packet p : packets) {
            one.clear();
            Types.writeVarInt(one, p.id());
            p.write(one);
            int len = one.readableBytes();
            if (compressor != null && len >= threshold) {
                byte[] body = new byte[len];
                one.readBytes(body);
                byte[] packed = compressor.encodeToBytes(body);
                Types.writeVarInt(out, packed.length);
                out.writeBytes(packed);
            } else {
                frame(out, one, len, compressor);
            }
        }
        delimiter(out, compressor);
        byte[] bytes = new byte[out.readableBytes()];
        out.readBytes(bytes);
        frames = new Frames(threshold, level, bytes);
        return bytes;
    }

    private static void frame(ByteBuf out, ByteBuf body, int len, CompressionEncoder compressor) {
        Types.writeVarInt(out, compressor != null ? len + 1 : len);
        if (compressor != null) out.writeByte(0);
        out.writeBytes(body);
    }

    private static void delimiter(ByteBuf out, CompressionEncoder compressor) {
        ByteBuf id = Unpooled.buffer(2);
        Types.writeVarInt(id, BundleDelimiter.ID);
        if (compressor != null && id.readableBytes() >= compressor.threshold()) {   // 임계값 0·1 — 구분자도 압축한다
            byte[] body = new byte[id.readableBytes()];
            id.readBytes(body);
            byte[] packed = compressor.encodeToBytes(body);
            Types.writeVarInt(out, packed.length);
            out.writeBytes(packed);
            return;
        }
        frame(out, id, id.readableBytes(), compressor);
    }
}

package org.domi.furnace.compat.nms;

import io.netty.buffer.Unpooled;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import org.domi.furnace.compat.CompatInternals;
import org.domi.furnace.api.internal.PacketCodecInternals;
import org.domi.furnace.api.packet.PacketDirection;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.schema.PacketDef;
import org.domi.furnace.api.packet.schema.PacketSchema;

/**
 * play 단계 패킷을 본문 바이트로 오가는 길: Furnace 패킷 ↔ 서버 코덱 ↔ 바이트 ↔ 패킷 클래스의 버퍼 생성자·{@code write} ↔ NMS 패킷. 값끼리 바로 바꾸는 다리
 * ({@link SchemaPacketBridge} 등)가 없는 종류에만 쓴다 — 바이트를 두 번 만들고 읽어 느리지만 값의 모양을 따로 알 필요가 없다. 전체 껍데기에서만 된다.
 */
final class PacketBytes {

    private PacketBytes() {}

    private static final Map<PacketType<?>, Kind> KINDS = new ConcurrentHashMap<>();

    /** 종류 하나의 길. body 가 null 이면 없다. */
    private record Kind(PacketDef def, int id, NmsPacketCodecs.Body body) {}

    private static Kind kind(PacketType<?> t) { return KINDS.computeIfAbsent(t, PacketBytes::find); }

    private static Kind find(PacketType<?> t) {
        PacketDef d = SchemaPacketReverse.def(t).orElse(null);
        if (d == null) return new Kind(null, -1, null);
        NmsPacketCodecs.Body body = NmsPacketCodecs.ownBody(d);
        return new Kind(d, body == null ? -1 : NmsPacketCodecs.wireId(d), body);
    }

    /** 이 종류를 바이트로 오갈 수 있는가. */
    static boolean supports(PacketType<?> t) {
        Kind k = kind(t);
        return k.body != null && codec().readable(k.def.direction(), k.id);
    }

    private static Kind need(PacketType<?> t, String call) {
        if (t == null || !supports(t)) throw new UnsupportedNmsCall(call, "there is no conversion between the server packet and the NMS packet for this kind");
        return kind(t);
    }

    static Packet<?> fromFurnace(org.domi.furnace.api.packet.Packet p) { return read(p.type(), write(p)); }

    /** Furnace 패킷의 본문. */
    static byte[] write(org.domi.furnace.api.packet.Packet p) {
        need(p.type(), "fromFurnace(" + p.type() + ")");
        return codec().encode(p).body();
    }

    /** 본문 → NMS 패킷. */
    static Packet<?> read(PacketType<?> t, byte[] body) {
        Kind k = need(t, "fromFurnace(" + t + ")");
        FriendlyByteBuf in = new FriendlyByteBuf(Unpooled.wrappedBuffer(body));
        Packet<?> out = k.body.read(in);
        if (in.isReadable()) throw new IllegalArgumentException(t + ": " + in.readableBytes() + " bytes were left unread");
        return out;
    }

    static org.domi.furnace.api.packet.Packet toFurnace(PacketType<?> t, Packet<?> p) { return toFurnace(t, write(t, p)); }

    /** 본문 → Furnace 패킷. */
    static org.domi.furnace.api.packet.Packet toFurnace(PacketType<?> t, byte[] body) {
        Kind k = need(t, "toFurnace(" + t + ")");
        return codec().decode(k.def.direction(), k.id, body).packet();
    }

    /** NMS 패킷의 본문. */
    static byte[] write(PacketType<?> t, Packet<?> p) {
        return NmsPacketCodecs.bytes(need(t, "toFurnace(" + p.getClass().getName() + ")").body, p);
    }

    /** 보내는 패킷 클래스 → Furnace 종류(play 단계에 없으면 null). */
    static PacketType<?> clientbound(Class<?> packet) {
        PacketDef d = PacketSchema.current().packetByClass(packet.getName()).orElse(null);
        if (d == null || d.direction() != PacketDirection.CLIENTBOUND) return null;
        return org.domi.furnace.api.packet.PacketTypes.byName(PacketDirection.CLIENTBOUND, "minecraft:" + d.wireName());
    }

    private static PacketCodecInternals codec() { return CompatInternals.get().packetCodec(); }
}

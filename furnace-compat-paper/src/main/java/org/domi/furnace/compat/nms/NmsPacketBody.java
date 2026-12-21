package org.domi.furnace.compat.nms;

import org.domi.furnace.api.packet.GenericPacket;

/** 생성된 패킷 shim 의 {@code new XxxPacket(FriendlyByteBuf)} 가 쓰는 본문 읽기(서버 코덱 다리). */
public final class NmsPacketBody {

    private NmsPacketBody() {}

    /**
     * NMS {@code new XxxPacket(FriendlyByteBuf)} 의 몸통: 버퍼에 남은 와이어 본문(id 없이)을 서버 코덱으로 읽어, 같은 종류 shim 의 필드 값을
     * 필드 순서대로 돌려준다(생성된 shim 의 FriendlyByteBuf 생성자가 쓴다). 읽을 수 없는 종류·본문이면 {@link UnsupportedNmsCall} 이나 IllegalArgumentException.
     * 읽은 만큼 버퍼의 읽기 위치가 끝으로 간다(바닐라 생성자도 본문을 끝까지 읽는다).
     */
    public static Object[] readBody(String schemaKey, net.minecraft.network.FriendlyByteBuf buf) {
        String wire = schemaKey.substring(schemaKey.lastIndexOf('/') + 1);
        byte[] body = new byte[buf.readableBytes()];
        buf.readBytes(body);
        org.domi.furnace.api.packet.Packet p = NmsChunks.bridge().decodeClientboundBody(wire, body);
        net.minecraft.network.protocol.Packet<?> shim;
        if (p instanceof org.domi.furnace.api.packet.FieldBacked f) shim = SchemaPacketReverse.fromFurnace(f);
        else if (p instanceof GenericPacket g) shim = SchemaPacketReverse.fromFurnace(g);
        else throw new UnsupportedNmsCall("new " + schemaKey + "(FriendlyByteBuf)", "a packet kind that has no field list");
        return ((SchemaPacket) shim).schemaValues();
    }
}

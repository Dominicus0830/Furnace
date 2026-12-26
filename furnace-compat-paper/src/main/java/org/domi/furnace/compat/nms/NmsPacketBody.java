package org.domi.furnace.compat.nms;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;

/** 생성된 패킷 shim 의 {@code new XxxPacket(FriendlyByteBuf)}·{@code write} 가 쓰는 본문 읽기·쓰기(서버 코덱 다리). */
public final class NmsPacketBody {

    private NmsPacketBody() {}

    /**
     * NMS {@code new XxxPacket(FriendlyByteBuf)} 의 몸통: 버퍼에 있는 와이어 본문(id 없이)을 서버 코덱으로 읽어, 같은 종류 shim 의 필드 값을
     * 필드 순서대로 돌려준다(생성된 shim 의 FriendlyByteBuf 생성자가 쓴다). 읽을 수 없는 종류·본문이면 {@link UnsupportedNmsCall} 이나 IllegalArgumentException.
     * 버퍼의 읽기 위치는 바닐라 생성자처럼 본문이 끝나는 곳으로 간다(뒤에 다른 것이 있으면 남는다).
     */
    public static Object[] readBody(String schemaKey, FriendlyByteBuf buf) {
        // 손 타입 패킷(순간이동 등)까지 모든 종류를 Furnace → shim 변환 한 길로
        if (!(NmsPacketCodecs.bridge(schemaKey).read(buf) instanceof SchemaPacket shim)) {
            throw new UnsupportedNmsCall("new " + schemaKey + "(FriendlyByteBuf)", "a packet kind that has no field list");
        }
        return shim.schemaValues();
    }

    /** NMS {@code Packet#write(FriendlyByteBuf)} 의 몸통: 서버가 이 종류를 내보낼 때와 같은 본문을 쓴다. */
    public static void writeBody(String schemaKey, Packet<?> packet, FriendlyByteBuf buf) { NmsPacketCodecs.bridge(schemaKey).write(buf, packet); }
}

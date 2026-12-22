package org.domi.furnace.compat.nms;

/** 생성된 패킷 shim 의 {@code new XxxPacket(FriendlyByteBuf)} 가 쓰는 본문 읽기(서버 코덱 다리). */
public final class NmsPacketBody {

    private NmsPacketBody() {}

    /**
     * NMS {@code new XxxPacket(FriendlyByteBuf)} 의 몸통: 버퍼에 있는 와이어 본문(id 없이)을 서버 코덱으로 읽어, 같은 종류 shim 의 필드 값을
     * 필드 순서대로 돌려준다(생성된 shim 의 FriendlyByteBuf 생성자가 쓴다). 읽을 수 없는 종류·본문이면 {@link UnsupportedNmsCall} 이나 IllegalArgumentException.
     * 버퍼의 읽기 위치는 바닐라 생성자처럼 본문이 끝나는 곳으로 간다(뒤에 다른 것이 있으면 남는다).
     */
    public static Object[] readBody(String schemaKey, net.minecraft.network.FriendlyByteBuf buf) {
        // 손 타입 패킷(순간이동 등)까지 모든 종류를 Furnace → shim 변환 한 길로
        if (!(NmsPacketCodecs.bridge(schemaKey).decode(buf) instanceof SchemaPacket shim)) {
            throw new UnsupportedNmsCall("new " + schemaKey + "(FriendlyByteBuf)", "a packet kind that has no field list");
        }
        return shim.schemaValues();
    }
}

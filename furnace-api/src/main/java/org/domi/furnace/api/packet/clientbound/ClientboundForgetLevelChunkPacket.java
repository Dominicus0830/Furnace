// 청크 버리기(클라이언트가 그 청크를 지운다). x·z 는 청크 좌표.
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundForgetLevelChunkPacket(int x, int z) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundForgetLevelChunkPacket> type() { return PacketTypes.Clientbound.FORGET_LEVEL_CHUNK; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("x", x).with("z", z); }

    public static ClientboundForgetLevelChunkPacket of(PacketStruct f) {
        return new ClientboundForgetLevelChunkPacket((Integer) f.get("x"), (Integer) f.get("z"));
    }
}

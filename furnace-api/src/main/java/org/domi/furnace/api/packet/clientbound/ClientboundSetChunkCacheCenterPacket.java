// 클라이언트 청크 캐시 중심(청크 좌표). 플레이어가 다른 청크로 넘어갈 때 서버가 보낸다.
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundSetChunkCacheCenterPacket(int x, int z) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundSetChunkCacheCenterPacket> type() { return PacketTypes.Clientbound.SET_CHUNK_CACHE_CENTER; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("x", x).with("z", z); }

    public static ClientboundSetChunkCacheCenterPacket of(PacketStruct f) { return new ClientboundSetChunkCacheCenterPacket((Integer) f.get("x"), (Integer) f.get("z")); }
}

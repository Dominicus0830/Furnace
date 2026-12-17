// 클라이언트 시야 거리(청크).
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundSetChunkCacheRadiusPacket(int radius) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundSetChunkCacheRadiusPacket> type() { return PacketTypes.Clientbound.SET_CHUNK_CACHE_RADIUS; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("radius", radius); }

    public static ClientboundSetChunkCacheRadiusPacket of(PacketStruct f) { return new ClientboundSetChunkCacheRadiusPacket((Integer) f.get("radius")); }
}

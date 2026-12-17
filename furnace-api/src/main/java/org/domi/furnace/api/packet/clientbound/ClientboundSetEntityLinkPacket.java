// 목줄 잇기. sourceId 엔티티가 destId 엔티티에 묶여 보인다(destId 0 = 풀기).
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundSetEntityLinkPacket(int sourceId, int destId) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundSetEntityLinkPacket> type() { return PacketTypes.Clientbound.SET_ENTITY_LINK; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("source_id", sourceId).with("dest_id", destId); }

    public static ClientboundSetEntityLinkPacket of(PacketStruct f) { return new ClientboundSetEntityLinkPacket((Integer) f.get("source_id"), (Integer) f.get("dest_id")); }
}

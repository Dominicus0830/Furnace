// 엔티티 이벤트(피격·죽음·토템 등 상태 바이트). 이벤트 번호는 엔티티 종류마다 뜻이 다르다(바닐라 Entity#handleEntityEvent).
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundEntityEventPacket(int entityId, byte eventId) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundEntityEventPacket> type() { return PacketTypes.Clientbound.ENTITY_EVENT; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("entity_id", entityId).with("event_id", eventId); }

    public static ClientboundEntityEventPacket of(PacketStruct f) { return new ClientboundEntityEventPacket((Integer) f.get("entity_id"), (Byte) f.get("event_id")); }
}

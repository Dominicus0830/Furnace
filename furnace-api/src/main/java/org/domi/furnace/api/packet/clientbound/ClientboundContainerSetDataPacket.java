// 창의 숫자 값 하나(화로 불·진행도, 양조 시간, 마법 부여 비용 등). containerId u8, id·value 는 i16.
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundContainerSetDataPacket(int containerId, int id, int value) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundContainerSetDataPacket> type() { return PacketTypes.Clientbound.CONTAINER_SET_DATA; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("container_id", containerId).with("id", id).with("value", value); }

    public static ClientboundContainerSetDataPacket of(PacketStruct f) { return new ClientboundContainerSetDataPacket((Integer) f.get("container_id"), (Integer) f.get("id"), (Integer) f.get("value")); }
}

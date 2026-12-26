// 말·당나귀 등 탈것 인벤토리 창 열기. containerId 는 u8, size 는 탈것 인벤토리 칸 수(안장·갑옷 칸 포함), entityId 는 그 탈것.
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundHorseScreenOpenPacket(int containerId, int size, int entityId) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundHorseScreenOpenPacket> type() { return PacketTypes.Clientbound.HORSE_SCREEN_OPEN; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("container_id", containerId).with("size", size).with("entity_id", entityId); }

    public static ClientboundHorseScreenOpenPacket of(PacketStruct f) { return new ClientboundHorseScreenOpenPacket((Integer) f.get("container_id"), (Integer) f.get("size"), (Integer) f.get("entity_id")); }
}

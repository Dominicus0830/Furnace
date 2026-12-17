// 창 열기. type 은 "minecraft:generic_9x3" 같은 메뉴 종류 이름.
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.text.Text;

public record ClientboundOpenScreenPacket(int containerId, String menuType, Text title) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundOpenScreenPacket> type() { return PacketTypes.Clientbound.OPEN_SCREEN; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("container_id", containerId).with("type", menuType).with("title", title); }

    public static ClientboundOpenScreenPacket of(PacketStruct f) { return new ClientboundOpenScreenPacket((Integer) f.get("container_id"), (String) f.get("type"), (Text) f.get("title")); }
}

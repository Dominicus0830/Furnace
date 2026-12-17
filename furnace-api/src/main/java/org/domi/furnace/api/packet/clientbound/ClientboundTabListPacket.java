// 탭 목록 머리말·꼬리말.
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.text.Text;

public record ClientboundTabListPacket(Text header, Text footer) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundTabListPacket> type() { return PacketTypes.Clientbound.TAB_LIST; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("header", header).with("footer", footer); }

    public static ClientboundTabListPacket of(PacketStruct f) { return new ClientboundTabListPacket((Text) f.get("header"), (Text) f.get("footer")); }
}
